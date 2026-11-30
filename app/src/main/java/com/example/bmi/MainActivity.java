package com.example.bmi;

import androidx.appcompat.app.AppCompatActivity;

import android.os.Bundle;
import android.text.InputType;
import android.view.View;
import android.widget.Button;
import android.widget.EditText;
import android.widget.LinearLayout;
import android.widget.TextView;
import android.widget.Toast;

import com.google.android.gms.tasks.Task;
import com.google.firebase.auth.FirebaseAuth;
import com.google.firebase.auth.FirebaseUser;
import com.google.firebase.firestore.DocumentReference;
import com.google.firebase.firestore.DocumentSnapshot;
import com.google.firebase.firestore.FieldValue;
import com.google.firebase.firestore.FirebaseFirestore;
import com.google.firebase.firestore.QueryDocumentSnapshot;
import com.google.firebase.firestore.QuerySnapshot;
import com.google.firebase.firestore.WriteBatch;

import java.util.HashMap;
import java.util.Map;

public class MainActivity extends AppCompatActivity {
    private LinearLayout root;
    private FirebaseAuth auth;
    private FirebaseFirestore firestore;
    private boolean inboxLoading = false;

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        setContentView(R.layout.activity_main);
        root = findViewById(R.id.contentRoot);
        auth = FirebaseAuth.getInstance();
        firestore = FirebaseFirestore.getInstance();

        FirebaseUser current = auth.getCurrentUser();
        if (current == null) {
            showLogin("");
        } else {
            verifyTeacher(current);
        }
    }

    private void showLogin(String message) {
        root.removeAllViews();
        addText(root, "HTVA Ck – Giáo viên", 26, true);
        addText(root, "Đăng nhập bằng tài khoản giáo viên được quản trị viên cấp.", 15, false);
        if (message != null && !message.isEmpty()) addText(root, message, 14, false);

        EditText email = addInput(root, "Email giáo viên", false);
        email.setInputType(InputType.TYPE_CLASS_TEXT | InputType.TYPE_TEXT_VARIATION_EMAIL_ADDRESS);
        EditText password = addInput(root, "Mật khẩu", true);
        Button signIn = addButton(root, "Đăng nhập");
        Button reset = addButton(root, "Quên mật khẩu");
        TextView status = addText(root, "", 14, false);

        signIn.setOnClickListener(v -> {
            String emailValue = email.getText().toString().trim();
            String passwordValue = password.getText().toString();
            if (emailValue.isEmpty() || passwordValue.isEmpty()) {
                status.setText("Vui lòng nhập email và mật khẩu.");
                return;
            }
            signIn.setEnabled(false);
            status.setText("Đang xác thực tài khoản...");
            auth.signInWithEmailAndPassword(emailValue, passwordValue)
                    .addOnSuccessListener(result -> {
                        FirebaseUser user = result.getUser();
                        if (user == null) {
                            signIn.setEnabled(true);
                            status.setText("Firebase không trả về thông tin tài khoản.");
                            return;
                        }
                        if (!user.isEmailVerified()) {
                            user.sendEmailVerification()
                                    .addOnCompleteListener(task -> {
                                        auth.signOut();
                                        showLogin(task.isSuccessful()
                                                ? "Vui lòng xác minh email qua liên kết vừa gửi, sau đó đăng nhập lại."
                                                : "Email chưa được xác minh. Hãy liên hệ quản trị viên để được hỗ trợ.");
                                    });
                            return;
                        }
                        verifyTeacher(user);
                    })
                    .addOnFailureListener(error -> {
                        signIn.setEnabled(true);
                        status.setText("Đăng nhập thất bại. Vui lòng kiểm tra email và mật khẩu.");
                    });
        });

        reset.setOnClickListener(v -> {
            String emailValue = email.getText().toString().trim();
            if (emailValue.isEmpty()) {
                status.setText("Nhập email để nhận liên kết đặt lại mật khẩu.");
                return;
            }
            auth.sendPasswordResetEmail(emailValue)
                    .addOnSuccessListener(unused -> status.setText("Đã gửi email đặt lại mật khẩu nếu tài khoản tồn tại."))
                    .addOnFailureListener(error -> status.setText("Chưa thể gửi email đặt lại mật khẩu. Vui lòng thử lại."));
        });
    }

    private void verifyTeacher(FirebaseUser user) {
        if (!user.isEmailVerified()) {
            user.sendEmailVerification().addOnCompleteListener(task -> {
                auth.signOut();
                showLogin(task.isSuccessful()
                        ? "Vui lòng xác minh email qua liên kết vừa gửi, sau đó đăng nhập lại."
                        : "Email chưa được xác minh. Hãy liên hệ quản trị viên để được hỗ trợ.");
            });
            return;
        }
        root.removeAllViews();
        addText(root, "Đang kiểm tra quyền giáo viên...", 16, false);
        firestore.collection("HTVAData")
                .document("_SYSTEM")
                .collection("TEACHERS")
                .document(user.getUid())
                .get()
                .addOnSuccessListener(snapshot -> {
                    boolean active = snapshot.exists()
                            && "TEACHER".equals(snapshot.getString("role"))
                            && "ACTIVE".equals(snapshot.getString("status"));
                    if (!active) {
                        auth.signOut();
                        showLogin("Tài khoản chưa được cấp quyền giáo viên hoặc đã bị vô hiệu hóa.");
                        return;
                    }
                    loadInbox();
                })
                .addOnFailureListener(error -> {
                    auth.signOut();
                    showLogin("Không thể xác minh quyền giáo viên. Hãy kiểm tra kết nối và cấu hình Firestore.");
                });
    }

    private void loadInbox() {
        if (inboxLoading) return;
        inboxLoading = true;
        root.removeAllViews();
        addText(root, "Bài nộp của học sinh", 24, true);
        addText(root, "Danh sách các lượt làm bài đã nộp trên toàn hệ thống.", 14, false);
        Button refresh = addButton(root, "Làm mới");
        refresh.setOnClickListener(v -> loadInbox());
        Button signOut = addButton(root, "Đăng xuất");
        signOut.setOnClickListener(v -> {
            auth.signOut();
            showLogin("");
        });
        TextView status = addText(root, "Đang tải bài nộp...", 14, false);

        firestore.collectionGroup("LEARNING_ATTEMPTS")
                .whereEqualTo("status", "SUBMITTED")
                .get()
                .addOnSuccessListener(snapshot -> {
                    inboxLoading = false;
                    status.setText(snapshot.isEmpty() ? "Chưa có bài nộp nào." : "Đã tải " + snapshot.size() + " lượt làm bài.");
                    for (QueryDocumentSnapshot attempt : snapshot) {
                        renderAttempt(attempt);
                    }
                })
                .addOnFailureListener(error -> {
                    inboxLoading = false;
                    String code = error instanceof com.google.firebase.firestore.FirebaseFirestoreException\n                            ? ((com.google.firebase.firestore.FirebaseFirestoreException) error).getCode().name()\n                            : error.getClass().getSimpleName();\n                    android.util.Log.e("HTVACkInbox", "Teacher inbox query failed: " + code, error);\n                    String detail = error.getMessage() == null ? "" : error.getMessage();\n                    status.setText("Không tải được bài nộp (" + code + "). " + detail);
                });
    }

    private void renderAttempt(QueryDocumentSnapshot attempt) {
        String studentUid = attempt.getReference().getParent().getParent().getId();
        String ownerUid = attempt.getString("owner_uid");
        String deviceId = attempt.getString("device_id");
        String attemptId = attempt.getId();
        LinearLayout card = new LinearLayout(this);
        card.setOrientation(LinearLayout.VERTICAL);
        card.setPadding(12, 12, 12, 12);
        card.setBackgroundColor(0xFFF1F5F9);
        LinearLayout.LayoutParams cardParams = new LinearLayout.LayoutParams(-1, -2);
        cardParams.topMargin = 12;
        root.addView(card, cardParams);

        addText(card, attempt.getString("exam_name") == null ? attempt.getString("exam_id") : attempt.getString("exam_name"), 18, true);
        addText(card, "UID học sinh: " + (ownerUid == null ? "Chưa xác định (dữ liệu cũ)" : ownerUid), 12, false);
        addText(card, "Thiết bị: " + (deviceId == null ? "—" : deviceId), 12, false);
        addText(card, "Mã lượt: " + attemptId, 12, false);
        addText(card, "Trạng thái: " + attempt.getString("grading_status"), 13, false);
        addText(card, "Điểm trắc nghiệm: " + safeNumber(attempt.get("earned_automatic_score"))
                + " / " + safeNumber(attempt.get("maximum_score")), 14, true);

        TextView answerStatus = addText(card, "Đang tải câu trả lời...", 13, false);
        attempt.getReference().collection("ANSWERS").get()
                .addOnSuccessListener(answers -> {
                    answerStatus.setText(answers.isEmpty() ? "Không tìm thấy câu trả lời." : "Câu trả lời (" + answers.size() + ")");
                    for (DocumentSnapshot answer : answers.getDocuments()) {
                        String questionId = answer.getString("question_id");
                        String type = answer.getString("question_type");
                        String prompt = answer.getString("question_content");
                        String text = "ESSAY".equals(type) ? answer.getString("essay_text") : answer.getString("selected_option_id");
                        addText(card, "Câu " + questionId + " • " + type
                                + (prompt == null || prompt.isEmpty() ? "" : "\nNội dung câu hỏi (bản gửi kèm): " + prompt)
                                + "\nTrả lời: " + (text == null ? "" : text), 14, false);
                    }
                })
                .addOnFailureListener(error -> answerStatus.setText("Không tải được câu trả lời."));

        firestore.collection("HTVAData").document(studentUid)
                .collection("ESSAY_SUBMISSIONS")
                .whereEqualTo("attempt_id", attemptId)
                .get()
                .addOnSuccessListener(essays -> {
                    for (DocumentSnapshot essay : essays.getDocuments()) {
                        renderEssayGrading(card, essay);
                    }
                })
                .addOnFailureListener(error -> addText(card, "Không tải được phần tự luận.", 13, false));
    }

    private void renderEssayGrading(LinearLayout card, DocumentSnapshot essay) {
        addText(card, "Bài tự luận • " + essay.getString("question_id"), 15, true);
        String prompt = essay.getString("question_content");
        if (prompt != null && !prompt.isEmpty()) addText(card, "Nội dung câu hỏi (bản gửi kèm): " + prompt, 14, false);
        addText(card, essay.getString("answer_text") == null ? "" : essay.getString("answer_text"), 14, false);
        String state = essay.getString("status");
        if ("GRADED".equals(state)) {
            addText(card, "Đã chấm: " + safeNumber(essay.get("awarded_score"))
                    + " / " + safeNumber(essay.get("maximum_score")), 14, true);
            String feedback = essay.getString("teacher_feedback");
            if (feedback != null && !feedback.isEmpty()) addText(card, "Nhận xét: " + feedback, 13, false);
            return;
        }
        if (!"PENDING_REVIEW".equals(state)) {
            addText(card, "Trạng thái: " + state, 13, false);
            return;
        }

        EditText score = addInput(card, "Điểm tối đa " + safeNumber(essay.get("maximum_score")), false);
        score.setInputType(InputType.TYPE_CLASS_NUMBER | InputType.TYPE_NUMBER_FLAG_DECIMAL);
        EditText feedback = addInput(card, "Nhận xét của giáo viên", false);
        feedback.setSingleLine(false);
        feedback.setMinLines(2);
        Button grade = addButton(card, "Lưu điểm và nhận xét");
        TextView result = addText(card, "", 13, false);
        grade.setOnClickListener(v -> saveGrade(essay, score, feedback, grade, result));
    }

    private void saveGrade(DocumentSnapshot essay, EditText scoreInput, EditText feedbackInput,
                           Button gradeButton, TextView result) {
        final double score;
        final double maximum;
        try {
            score = Double.parseDouble(scoreInput.getText().toString().trim());
            maximum = ((Number) essay.get("maximum_score")).doubleValue();
        } catch (Exception error) {
            result.setText("Vui lòng nhập điểm hợp lệ.");
            return;
        }
        if (!Double.isFinite(score) || !Double.isFinite(maximum) || score < 0 || score > maximum) {
            result.setText("Điểm phải nằm trong khoảng 0 đến " + maximum + ".");
            return;
        }

        FirebaseUser teacher = auth.getCurrentUser();
        if (teacher == null) {
            auth.signOut();
            showLogin("Phiên đăng nhập đã hết hạn. Vui lòng đăng nhập lại.");
            return;
        }

        DocumentReference submissionRef = essay.getReference();
        DocumentReference historyRef = submissionRef.collection("GRADING_HISTORY").document();
        Map<String, Object> grading = new HashMap<>();
        grading.put("awarded_score", score);
        grading.put("status", "GRADED");
        grading.put("graded_by", teacher.getUid());
        grading.put("graded_at", FieldValue.serverTimestamp());
        grading.put("teacher_feedback", feedbackInput.getText().toString().trim().substring(0, Math.min(4000, feedbackInput.getText().toString().trim().length())));
        grading.put("updated_at", FieldValue.serverTimestamp());

        Map<String, Object> history = new HashMap<>();
        history.put("submission_id", essay.getId());
        history.put("attempt_id", essay.getString("attempt_id"));
        history.put("owner_uid", essay.getString("owner_uid"));
        history.put("awarded_score", score);
        history.put("maximum_score", maximum);
        history.put("graded_by", teacher.getUid());
        history.put("graded_at", FieldValue.serverTimestamp());
        history.put("teacher_feedback", feedbackInput.getText().toString().trim().substring(0, Math.min(4000, feedbackInput.getText().toString().trim().length())));

        gradeButton.setEnabled(false);
        WriteBatch batch = firestore.batch();
        batch.update(submissionRef, grading);
        batch.set(historyRef, history);
        batch.commit()
                .addOnSuccessListener(unused -> {
                    result.setText("Đã lưu kết quả chấm.");
                    loadInbox();
                })
                .addOnFailureListener(error -> {
                    gradeButton.setEnabled(true);
                    result.setText("Không lưu được điểm. Kiểm tra quyền giáo viên và thử lại.");
                });
    }

    private String safeNumber(Object value) {
        if (value instanceof Number) return String.format(java.util.Locale.getDefault(), "%.2f", ((Number) value).doubleValue());
        return "0.00";
    }

    private TextView addText(LinearLayout parent, String value, int size, boolean bold) {
        TextView text = new TextView(this);
        text.setText(value == null ? "" : value);
        text.setTextSize(size);
        if (bold) text.setTypeface(null, android.graphics.Typeface.BOLD);
        text.setPadding(0, 8, 0, 6);
        parent.addView(text, new LinearLayout.LayoutParams(-1, -2));
        return text;
    }

    private EditText addInput(LinearLayout parent, String hint, boolean password) {
        EditText input = new EditText(this);
        input.setSingleLine(true);
        input.setHint(hint);
        input.setInputType(password
                ? InputType.TYPE_CLASS_TEXT | InputType.TYPE_TEXT_VARIATION_PASSWORD
                : InputType.TYPE_CLASS_TEXT);
        parent.addView(input, new LinearLayout.LayoutParams(-1, -2));
        return input;
    }

    private Button addButton(LinearLayout parent, String label) {
        Button button = new Button(this);
        button.setText(label);
        LinearLayout.LayoutParams params = new LinearLayout.LayoutParams(-1, -2);
        params.topMargin = 6;
        parent.addView(button, params);
        return button;
    }
}
