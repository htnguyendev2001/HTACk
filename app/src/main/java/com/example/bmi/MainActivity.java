package com.example.bmi;

import androidx.appcompat.app.AppCompatActivity;

import android.os.Bundle;
import android.text.InputType;
import android.view.View;
import android.widget.Button;
import android.widget.EditText;
import android.widget.LinearLayout;
import android.widget.ScrollView;
import android.widget.TextView;
import android.widget.Toast;

import com.google.firebase.FirebaseApp;
import com.google.firebase.Timestamp;
import com.google.firebase.auth.FirebaseAuth;
import com.google.firebase.firestore.DocumentSnapshot;
import com.google.firebase.firestore.FieldValue;
import com.google.firebase.firestore.FirebaseFirestore;
import com.google.firebase.firestore.QuerySnapshot;

import java.text.SimpleDateFormat;
import java.util.Date;
import java.util.HashMap;
import java.util.Locale;
import java.util.Map;

public class MainActivity extends AppCompatActivity {
    private LinearLayout root;
    private FirebaseAuth auth;
    private FirebaseFirestore firestore;
    private boolean teacherVerified = false;

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        if (FirebaseApp.initializeApp(this) == null) {
            showConfigurationError();
            return;
        }
        auth = FirebaseAuth.getInstance();
        firestore = FirebaseFirestore.getInstance();
        if (auth.getCurrentUser() == null) {
            showLogin();
        } else {
            verifyTeacherRegistry();
        }
    }

    private void createRoot(String title, String subtitle) {
        ScrollView scroll = new ScrollView(this);
        root = new LinearLayout(this);
        root.setOrientation(LinearLayout.VERTICAL);
        int padding = dp(20);
        root.setPadding(padding, padding, padding, padding);
        scroll.addView(root);
        setContentView(scroll);
        addText(title, 25, true);
        if (subtitle != null && !subtitle.isEmpty()) addText(subtitle, 14, false);
    }

    private void showConfigurationError() {
        createRoot("HTVA Ck", "Chưa thể kết nối Firebase.");
        addText("Không tìm thấy cấu hình Firebase của ứng dụng. Hãy đặt google-services.json đúng package com.htanh.appck tại thư mục HTACk/app/ rồi build lại.", 15, false);
    }

    private void showLogin() {
        createRoot("Đăng nhập giáo viên", "Sử dụng tài khoản giáo viên do quản trị viên cấp.");
        EditText email = addInput("Email", false);
        email.setInputType(InputType.TYPE_CLASS_TEXT | InputType.TYPE_TEXT_VARIATION_EMAIL_ADDRESS);
        EditText password = addInput("Mật khẩu", true);
        Button login = addButton("Đăng nhập");
        TextView status = addText("", 14, false);
        login.setOnClickListener(v -> {
            String emailValue = email.getText().toString().trim();
            String passwordValue = password.getText().toString();
            if (emailValue.isEmpty() || passwordValue.isEmpty()) {
                status.setText("Vui lòng nhập email và mật khẩu.");
                return;
            }
            login.setEnabled(false);
            status.setText("Đang xác thực...");
            auth.signInWithEmailAndPassword(emailValue, passwordValue)
                    .addOnSuccessListener(result -> verifyTeacherRegistry())
                    .addOnFailureListener(error -> {
                        login.setEnabled(true);
                        status.setText("Đăng nhập thất bại. Vui lòng kiểm tra thông tin tài khoản.");
                    });
        });
    }

    private void verifyTeacherRegistry() {
        if (auth.getCurrentUser() == null) {
            showLogin();
            return;
        }
        String uid = auth.getCurrentUser().getUid();
        createRoot("Đang xác minh tài khoản", "Kiểm tra quyền giáo viên trên hệ thống.");
        firestore.collection("HTVATeachers").document(uid).get()
                .addOnSuccessListener(document -> {
                    boolean allowed = document.exists()
                            && "TEACHER".equals(document.getString("role"))
                            && "ACTIVE".equals(document.getString("status"));
                    if (allowed) {
                        teacherVerified = true;
                        loadTeacherInbox();
                    } else {
                        auth.signOut();
                        teacherVerified = false;
                        showLogin();
                        Toast.makeText(this, "Tài khoản chưa được cấp quyền giáo viên.", Toast.LENGTH_LONG).show();
                    }
                })
                .addOnFailureListener(error -> {
                    auth.signOut();
                    teacherVerified = false;
                    showLogin();
                    Toast.makeText(this, "Không thể xác minh quyền giáo viên. Vui lòng thử lại.", Toast.LENGTH_LONG).show();
                });
    }

    private void loadTeacherInbox() {
        if (!teacherVerified || auth.getCurrentUser() == null) {
            verifyTeacherRegistry();
            return;
        }
        createRoot("Bài tự luận của học sinh", "Danh sách bài đã nộp và trạng thái chấm điểm.");
        Button refresh = addButton("Làm mới");
        Button logout = addButton("Đăng xuất");
        TextView status = addText("Đang tải bài nộp...", 14, false);
        refresh.setOnClickListener(v -> loadTeacherInbox());
        logout.setOnClickListener(v -> {
            auth.signOut();
            teacherVerified = false;
            showLogin();
        });

        firestore.collectionGroup("ESSAY_SUBMISSIONS").get()
                .addOnSuccessListener(snapshot -> renderSubmissions(snapshot, status))
                .addOnFailureListener(error -> status.setText("Không tải được bài nộp. Kiểm tra quyền Firestore và cấu hình tài khoản giáo viên."));
    }

    private void renderSubmissions(QuerySnapshot snapshot, TextView status) {
        status.setText("");
        int shown = 0;
        for (DocumentSnapshot item : snapshot.getDocuments()) {
            String state = item.getString("status");
            if (!"PENDING_REVIEW".equals(state) && !"GRADED".equals(state)) continue;
            addSubmissionCard(item);
            shown++;
        }
        if (shown == 0) addText("Chưa có bài tự luận đã nộp cần xem.", 15, false);
    }

    private void addSubmissionCard(DocumentSnapshot item) {
        String examName = value(item, "exam_name", value(item, "exam_id", "Bài kiểm tra"));
        String examId = value(item, "exam_id", "");
        String questionId = value(item, "question_id", "");
        String attemptId = value(item, "attempt_id", "");
        String answer = value(item, "answer_text", "");
        String state = value(item, "status", "");
        double maximum = item.getDouble("maximum_score") == null ? 0.0 : item.getDouble("maximum_score");
        Timestamp submitted = item.getTimestamp("submitted_at");

        addDivider();
        addText(examName, 18, true);
        addText("Mã đề: " + examId + " • Câu hỏi: " + questionId, 13, false);
        addText("Mã lượt: " + attemptId, 12, false);
        if (submitted != null) {
            SimpleDateFormat formatter = new SimpleDateFormat("dd/MM/yyyy HH:mm", Locale.getDefault());
            addText("Nộp lúc: " + formatter.format(submitted.toDate()), 12, false);
        }
        addText("Trạng thái: " + ("GRADED".equals(state) ? "Đã chấm" : "Chờ chấm"), 14, true);
        addText("Nội dung trả lời:", 14, true);
        addText(answer.isEmpty() ? "(Không có nội dung)" : answer, 14, false);

        if ("GRADED".equals(state)) {
            Double awarded = item.getDouble("awarded_score");
            addText("Điểm: " + (awarded == null ? "—" : awarded) + " / " + maximum, 14, true);
            String feedback = value(item, "teacher_feedback", "");
            if (!feedback.isEmpty()) addText("Nhận xét: " + feedback, 14, false);
            return;
        }

        EditText score = addInput("Điểm (tối đa " + maximum + ")", false);
        score.setInputType(InputType.TYPE_CLASS_NUMBER | InputType.TYPE_NUMBER_FLAG_DECIMAL);
        EditText feedback = addInput("Nhận xét của giáo viên", false);
        feedback.setMinLines(2);
        Button grade = addButton("Lưu kết quả chấm");
        TextView result = addText("", 13, false);
        grade.setOnClickListener(v -> {
            String rawScore = score.getText().toString().trim();
            double awarded;
            try {
                awarded = Double.parseDouble(rawScore);
            } catch (Exception error) {
                result.setText("Vui lòng nhập điểm hợp lệ.");
                return;
            }
            if (awarded < 0 || awarded > maximum) {
                result.setText("Điểm phải nằm trong khoảng 0 đến " + maximum + ".");
                return;
            }
            if (auth.getCurrentUser() == null) {
                showLogin();
                return;
            }
            Map<String, Object> updates = new HashMap<>();
            updates.put("awarded_score", awarded);
            updates.put("status", "GRADED");
            updates.put("graded_at", FieldValue.serverTimestamp());
            updates.put("teacher_feedback", feedback.getText().toString().trim());
            updates.put("graded_by", auth.getCurrentUser().getUid());
            grade.setEnabled(false);
            item.getReference().update(updates)
                    .addOnSuccessListener(unused -> {
                        Toast.makeText(this, "Đã lưu kết quả chấm.", Toast.LENGTH_SHORT).show();
                        loadTeacherInbox();
                    })
                    .addOnFailureListener(error -> {
                        grade.setEnabled(true);
                        result.setText("Không lưu được kết quả. Vui lòng thử lại.");
                    });
        });
    }

    private String value(DocumentSnapshot item, String key, String fallback) {
        String value = item.getString(key);
        return value == null ? fallback : value;
    }

    private TextView addText(String value, int size, boolean bold) {
        TextView text = new TextView(this);
        text.setText(value);
        text.setTextSize(size);
        if (bold) text.setTypeface(null, android.graphics.Typeface.BOLD);
        text.setPadding(0, dp(8), 0, dp(6));
        root.addView(text, new LinearLayout.LayoutParams(-1, -2));
        return text;
    }

    private EditText addInput(String hint, boolean password) {
        EditText input = new EditText(this);
        input.setHint(hint);
        input.setSingleLine(password);
        input.setInputType(password
                ? InputType.TYPE_CLASS_TEXT | InputType.TYPE_TEXT_VARIATION_PASSWORD
                : InputType.TYPE_CLASS_TEXT | InputType.TYPE_TEXT_FLAG_MULTI_LINE);
        root.addView(input, new LinearLayout.LayoutParams(-1, -2));
        return input;
    }

    private Button addButton(String label) {
        Button button = new Button(this);
        button.setText(label);
        LinearLayout.LayoutParams params = new LinearLayout.LayoutParams(-1, -2);
        params.topMargin = dp(6);
        root.addView(button, params);
        return button;
    }

    private void addDivider() {
        View divider = new View(this);
        divider.setBackgroundColor(0xFFDDDDDD);
        LinearLayout.LayoutParams params = new LinearLayout.LayoutParams(-1, dp(1));
        params.topMargin = dp(10);
        params.bottomMargin = dp(10);
        root.addView(divider, params);
    }

    private int dp(int value) {
        return Math.round(value * getResources().getDisplayMetrics().density);
    }
}
