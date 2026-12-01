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
import android.graphics.Color;
import android.graphics.drawable.GradientDrawable;
import android.view.Gravity;

import com.google.android.gms.tasks.Task;
import com.google.android.gms.tasks.Tasks;
import com.google.firebase.auth.FirebaseAuth;
import com.google.firebase.auth.FirebaseUser;
import com.google.firebase.firestore.DocumentReference;
import com.google.firebase.firestore.DocumentSnapshot;
import com.google.firebase.firestore.FieldValue;
import com.google.firebase.firestore.FirebaseFirestore;
import com.google.firebase.firestore.QueryDocumentSnapshot;
import com.google.firebase.firestore.QuerySnapshot;
import com.google.firebase.firestore.WriteBatch;

import java.util.ArrayList;
import java.util.List;
import java.util.HashMap;
import java.util.Map;

public class MainActivity extends AppCompatActivity {
    private LinearLayout root;
    private FirebaseAuth auth;
    private FirebaseFirestore firestore;
    private boolean inboxLoading = false;
    private String inboxFilter = "ALL";
    private String inboxSearch = "";
    private java.util.List<DocumentSnapshot> inboxItems = new java.util.ArrayList<>();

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
        root.setPadding(dp(18), dp(18), dp(18), dp(28));

        LinearLayout hero = panel(0xFFF28A3A, 20);
        addText(hero, "HTVA Ck", 14, true).setTextColor(Color.WHITE);
        TextView title = addText(hero, "Hộp thư bài nộp", 25, true);
        title.setTextColor(Color.WHITE);
        TextView subtitle = addText(hero, "Theo dõi và chấm bài làm của học sinh", 14, false);
        subtitle.setTextColor(0xFFFFF4EA);
        root.addView(hero, fullWidth());

        LinearLayout actions = new LinearLayout(this);
        actions.setOrientation(LinearLayout.HORIZONTAL);
        Button refresh = addButton(actions, "Làm mới");
        refresh.setOnClickListener(v -> loadInbox());
        Button signOut = addButton(actions, "Đăng xuất");
        signOut.setOnClickListener(v -> {
            auth.signOut();
            showLogin("");
        });
        root.addView(actions, fullWidth());

        TextView summary = addText(root, "Đang tải dữ liệu...", 14, false);
        summary.setTextColor(0xFF896D68);

        LinearLayout filters = new LinearLayout(this);
        filters.setOrientation(LinearLayout.HORIZONTAL);
        filters.setGravity(Gravity.CENTER_VERTICAL);
        addFilterButton(filters, "Tất cả", "ALL");
        addFilterButton(filters, "Chờ chấm", "PENDING");
        addFilterButton(filters, "Đã chấm", "GRADED");
        root.addView(filters, fullWidth());

        EditText search = addInput(root, "Tìm theo tên đề hoặc mã lượt làm", false);
        search.addTextChangedListener(new android.text.TextWatcher() {
            @Override public void beforeTextChanged(CharSequence s, int st, int count, int after) { }
            @Override public void onTextChanged(CharSequence s, int st, int before, int count) {
                inboxSearch = s.toString().trim().toLowerCase(java.util.Locale.ROOT);
                renderInboxList(summary);
            }
            @Override public void afterTextChanged(android.text.Editable e) { }
        });

        LinearLayout list = new LinearLayout(this);
        list.setOrientation(LinearLayout.VERTICAL);
        root.addView(list, fullWidth());

        firestore.collectionGroup("LEARNING_ATTEMPTS")
                .whereEqualTo("status", "SUBMITTED")
                .get()
                .addOnSuccessListener(snapshot -> {
                    inboxLoading = false;
                    inboxItems.clear();
                    inboxItems.addAll(snapshot.getDocuments());
                    summary.setText("Tổng " + inboxItems.size() + " lượt nộp bài");
                    renderInboxList(summary);
                })
                .addOnFailureListener(error -> {
                    inboxLoading = false;
                    String code = error instanceof com.google.firebase.firestore.FirebaseFirestoreException
                            ? ((com.google.firebase.firestore.FirebaseFirestoreException) error).getCode().name()
                            : error.getClass().getSimpleName();
                    android.util.Log.e("HTVACkInbox", "Teacher inbox query failed: " + code, error);
                    summary.setText("Không tải được bài nộp (" + code + "). " +
                            (error.getMessage() == null ? "" : error.getMessage()));
                });

        // Keep the list container after the search controls while asynchronous data loads.
        inboxListContainer = list;
        inboxSummaryView = summary;
    }

    private LinearLayout inboxListContainer;
    private TextView inboxSummaryView;

    private void addFilterButton(LinearLayout parent, String label, String value) {
        Button button = new Button(this);
        button.setText(label);
        button.setTextSize(12);
        button.setAllCaps(false);
        button.setMinWidth(0);
        button.setPadding(dp(8), dp(2), dp(8), dp(2));
        button.setOnClickListener(v -> {
            inboxFilter = value;
            renderInboxList(inboxSummaryView);
        });
        LinearLayout.LayoutParams params = new LinearLayout.LayoutParams(0, dp(44), 1f);
        params.setMargins(0, dp(4), dp(5), dp(8));
        parent.addView(button, params);
    }

    private void renderInboxList(TextView summary) {
        if (inboxListContainer == null) return;
        inboxListContainer.removeAllViews();
        int shown = 0;
        for (DocumentSnapshot item : inboxItems) {
            String grading = item.getString("grading_status");
            boolean graded = "GRADED".equalsIgnoreCase(grading)
                    || "COMPLETED".equalsIgnoreCase(grading);
            if ("PENDING".equals(inboxFilter) && graded) continue;
            if ("GRADED".equals(inboxFilter) && !graded) continue;
            String exam = item.getString("exam_name");
            if (exam == null) exam = item.getString("exam_id");
            String query = ((exam == null ? "" : exam) + " " + item.getId())
                    .toLowerCase(java.util.Locale.ROOT);
            if (!inboxSearch.isEmpty() && !query.contains(inboxSearch)) continue;
            renderAttempt(item);
            shown++;
        }
        if (shown == 0) {
            LinearLayout empty = panel(0xFFFFFFFF, 16);
            addText(empty, "Không có bài làm phù hợp", 17, true);
            addText(empty, "Thử đổi bộ lọc hoặc từ khóa tìm kiếm.", 13, false);
            inboxListContainer.addView(empty, fullWidth());
        }
        if (summary != null) summary.setText("Hiển thị " + shown + " / " + inboxItems.size() + " lượt nộp");
    }

    private LinearLayout panel(int color, int radiusDp) {
        LinearLayout panel = new LinearLayout(this);
        panel.setOrientation(LinearLayout.VERTICAL);
        panel.setPadding(dp(16), dp(14), dp(16), dp(14));
        GradientDrawable bg = new GradientDrawable();
        bg.setColor(color);
        bg.setCornerRadius(dp(radiusDp));
        bg.setStroke(dp(1), color == 0xFFF28A3A ? 0xFFF28A3A : 0xFFF2C4A8);
        panel.setBackground(bg);
        return panel;
    }

    private LinearLayout.LayoutParams fullWidth() {
        LinearLayout.LayoutParams p = new LinearLayout.LayoutParams(-1, -2);
        p.bottomMargin = dp(10);
        return p;
    }

    private int dp(float value) {
        return (int) (value * getResources().getDisplayMetrics().density + 0.5f);
    }

    private void renderAttempt(DocumentSnapshot attempt) {
        String studentUid = attempt.getReference().getParent().getParent().getId();
        String attemptId = attempt.getId();
        LinearLayout card = panel(0xFFFFFFFF, 16);
        inboxListContainer.addView(card, fullWidth());

        String examName = attempt.getString("exam_name");
        if (examName == null || examName.isEmpty()) examName = attempt.getString("exam_id");
        addText(card, examName == null ? "Bài nộp" : examName, 18, true);
        addText(card, "UID học sinh: " + (attempt.getString("owner_uid") == null
                ? "Chưa xác định (dữ liệu cũ)" : attempt.getString("owner_uid")), 12, false);
        addText(card, "Mã lượt: " + attemptId, 11, false);
        String gradingState = attempt.getString("grading_status");
        boolean isGraded = "GRADED".equalsIgnoreCase(gradingState)
                || "COMPLETED".equalsIgnoreCase(gradingState);
        TextView stateView = addText(card, isGraded ? "✓ ĐÃ CHẤM" : "● ĐANG CHỜ CHẤM", 12, true);
        stateView.setTextColor(isGraded ? 0xFF287A45 : 0xFFB66A16);
        addText(card, "Điểm trắc nghiệm: " + safeNumber(attempt.get("earned_automatic_score"))
                + " / " + safeNumber(attempt.get("maximum_score")), 14, true);

        LinearLayout details = new LinearLayout(this);
        details.setOrientation(LinearLayout.VERTICAL);
        details.setPadding(0, dp(8), 0, 0);
        details.setVisibility(View.GONE);
        Button expand = addButton(card, "Mở chi tiết bài nộp");
        expand.setOnClickListener(v -> {
            boolean opening = details.getVisibility() != View.VISIBLE;
            details.setVisibility(opening ? View.VISIBLE : View.GONE);
            expand.setText(opening ? "Thu gọn bài nộp" : "Mở chi tiết bài nộp");
        });
        card.addView(details, new LinearLayout.LayoutParams(-1, -2));

        Button delete = addButton(card, "Xóa bài nộp");
        delete.setTextColor(0xFFB3261E);
        delete.setOnClickListener(v -> confirmDeleteAttempt(attempt));

        TextView answerStatus = addText(details, "Đang tải câu trả lời...", 13, false);
        attempt.getReference().collection("ANSWERS").get()
                .addOnSuccessListener(answers -> {
                    answerStatus.setText(answers.isEmpty() ? "Không tìm thấy câu trả lời." : "Câu trả lời (" + answers.size() + ")");
                    for (DocumentSnapshot answer : answers.getDocuments()) {
                        String questionId = answer.getString("question_id");
                        String type = answer.getString("question_type");
                        String prompt = answer.getString("question_content");
                        String text = "ESSAY".equals(type) ? answer.getString("essay_text") : answer.getString("selected_option_id");
                        addText(details, "Câu " + questionId + " • " + type
                                + (prompt == null || prompt.isEmpty() ? "" : "\\nNội dung câu hỏi: " + prompt)
                                + "\\nTrả lời: " + (text == null ? "" : text), 14, false);
                    }
                })
                .addOnFailureListener(error -> answerStatus.setText("Không tải được câu trả lời."));

        firestore.collection("HTVAData").document(studentUid)
                .collection("ESSAY_SUBMISSIONS")
                .whereEqualTo("attempt_id", attemptId)
                .get()
                .addOnSuccessListener(essays -> {
                    for (DocumentSnapshot essay : essays.getDocuments()) {
                        renderEssayGrading(details, essay);
                    }
                })
                .addOnFailureListener(error -> addText(details, "Không tải được phần tự luận.", 13, false));
    }

    private void confirmDeleteAttempt(DocumentSnapshot attempt) {
        new androidx.appcompat.app.AlertDialog.Builder(this)
                .setTitle("Xóa bài nộp?")
                .setMessage("Bài làm, câu trả lời, bài tự luận và lịch sử chấm của lượt này sẽ bị xóa vĩnh viễn. Không thể hoàn tác.")
                .setNegativeButton("Hủy", (dialog, which) -> dialog.dismiss())
                .setPositiveButton("Xóa bài", (dialog, which) -> deleteAttemptData(attempt))
                .show();
    }

    private void deleteAttemptData(DocumentSnapshot attempt) {
        String studentUid = attempt.getReference().getParent().getParent().getId();
        String attemptId = attempt.getId();
        DocumentReference attemptRef = attempt.getReference();
        Toast.makeText(this, "Đang xóa bài nộp...", Toast.LENGTH_SHORT).show();

        attemptRef.collection("ANSWERS").get()
                .addOnSuccessListener(answers ->
                    firestore.collection("HTVAData").document(studentUid)
                            .collection("ESSAY_SUBMISSIONS")
                            .whereEqualTo("attempt_id", attemptId)
                            .get()
                            .addOnSuccessListener(essays -> {
                                List<Task<QuerySnapshot>> historyTasks = new ArrayList<>();
                                for (DocumentSnapshot essay : essays.getDocuments()) {
                                    historyTasks.add(essay.getReference().collection("GRADING_HISTORY").get());
                                }
                                Tasks.whenAllSuccess(historyTasks).addOnSuccessListener(historyResults -> {
                                    DocumentReference essayAttemptRef = firestore.collection("HTVAData").document(studentUid)
                                            .collection("ESSAY_ATTEMPTS").document(attemptId);
                                    essayAttemptRef.get().addOnSuccessListener(essayAttempt -> {
                                        int writeCount = answers.size() + essays.size() + 1 + (essayAttempt.exists() ? 1 : 0);
                                        for (Object result : historyResults) {
                                            if (result instanceof QuerySnapshot) writeCount += ((QuerySnapshot) result).size();
                                        }
                                        if (writeCount > 450) {
                                            Toast.makeText(this, "Bài có quá nhiều dữ liệu liên quan để xóa an toàn trong một lần. Hãy liên hệ quản trị viên.", Toast.LENGTH_LONG).show();
                                            return;
                                        }
                                        WriteBatch batch = firestore.batch();
                                        for (DocumentSnapshot answer : answers.getDocuments()) batch.delete(answer.getReference());
                                        for (DocumentSnapshot essay : essays.getDocuments()) batch.delete(essay.getReference());
                                        for (Object result : historyResults) {
                                            if (result instanceof QuerySnapshot) {
                                                for (DocumentSnapshot history : ((QuerySnapshot) result).getDocuments()) {
                                                    batch.delete(history.getReference());
                                                }
                                            }
                                        }
                                        if (essayAttempt.exists()) batch.delete(essayAttemptRef);
                                        batch.delete(attemptRef);
                                        batch.commit()
                                                .addOnSuccessListener(unused -> {
                                                    Toast.makeText(this, "Đã xóa bài nộp và dữ liệu liên quan.", Toast.LENGTH_LONG).show();
                                                    loadInbox();
                                                })
                                                .addOnFailureListener(error -> {
                                                    android.util.Log.e("HTVACkDelete", "Delete submission failed", error);
                                                    Toast.makeText(this, "Không thể xóa. Kiểm tra quyền giáo viên và Firestore Rules.", Toast.LENGTH_LONG).show();
                                                });
                                    }).addOnFailureListener(error ->
                                            Toast.makeText(this, "Không kiểm tra được dữ liệu tự luận; đã hủy thao tác xóa.", Toast.LENGTH_LONG).show());
                                }).addOnFailureListener(error ->
                                        Toast.makeText(this, "Không tải được lịch sử chấm; đã hủy thao tác xóa.", Toast.LENGTH_LONG).show());
                            })
                            .addOnFailureListener(error ->
                                    Toast.makeText(this, "Không tải được bài tự luận; đã hủy thao tác xóa.", Toast.LENGTH_LONG).show())
                )
                .addOnFailureListener(error ->
                        Toast.makeText(this, "Không tải được câu trả lời; đã hủy thao tác xóa.", Toast.LENGTH_LONG).show());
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
                    result.setText("Đã lưu kết quả chấm. Đang cập nhật tổng điểm...");
                    refreshAttemptGradeSummary(essay, score, feedbackInput.getText().toString().trim());
                })
                .addOnFailureListener(error -> {
                    gradeButton.setEnabled(true);
                    result.setText("Không lưu được điểm. Kiểm tra quyền giáo viên và thử lại.");
                });
    }

    private void refreshAttemptGradeSummary(DocumentSnapshot gradedEssay, double newlyAwarded,
                                             String feedbackText) {
        String attemptId = gradedEssay.getString("attempt_id");
        String studentUid = gradedEssay.getString("owner_uid");
        if (attemptId == null || studentUid == null) {
            loadInbox();
            return;
        }
        DocumentReference attemptRef = firestore.collection("HTVAData").document(studentUid)
                .collection("LEARNING_ATTEMPTS").document(attemptId);
        firestore.collection("HTVAData").document(studentUid).collection("ESSAY_SUBMISSIONS")
                .whereEqualTo("attempt_id", attemptId)
                .get()
                .addOnSuccessListener(snapshot -> {
                    double essayScore = 0d;
                    boolean hasPending = false;
                    for (DocumentSnapshot item : snapshot.getDocuments()) {
                        Object awarded = item.get("awarded_score");
                        if (awarded instanceof Number) essayScore += ((Number) awarded).doubleValue();
                        if ("PENDING_REVIEW".equals(item.getString("status"))) hasPending = true;
                    }
                    final double finalEssayScore = essayScore;
                    // Use the authoritative automatic score stored on the attempt.
                    Map<String, Object> aggregate = new HashMap<>();
                    aggregate.put("earned_final_score", finalEssayScore);
                    aggregate.put("grading_status", hasPending ? "PARTIALLY_GRADED" : "GRADED");
                    aggregate.put("updated_at", FieldValue.serverTimestamp());
                    if (!hasPending) aggregate.put("graded_at", FieldValue.serverTimestamp());
                    attemptRef.get().addOnSuccessListener(attempt -> {
                        Object auto = attempt.get("earned_automatic_score");
                        double autoScore = auto instanceof Number ? ((Number) auto).doubleValue() : 0d;
                        aggregate.put("earned_final_score", autoScore + finalEssayScore);
                        attemptRef.update(aggregate)
                                .addOnSuccessListener(unused -> loadInbox())
                                .addOnFailureListener(error -> {
                                    android.util.Log.e("HTVACkGrading", "Could not update attempt total", error);
                                    loadInbox();
                                });
                    }).addOnFailureListener(error -> {
                        android.util.Log.e("HTVACkGrading", "Could not load attempt after essay grading", error);
                        loadInbox();
                    });
                })
                .addOnFailureListener(error -> {
                    android.util.Log.e("HTVACkGrading", "Could not aggregate essay grades", error);
                    loadInbox();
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
