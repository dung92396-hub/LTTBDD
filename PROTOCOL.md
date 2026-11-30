# Giao thức liên kết – Sổ Tay Nâu

Tài liệu này mô tả **protocol** (hợp đồng) dùng để liên kết các màn hình UI với
tầng dữ liệu trong ứng dụng. Mọi màn hình chỉ làm việc qua interface trong gói
`com.example.notesapp.protocol`, không phụ thuộc trực tiếp vào lớp lưu trữ.

## 1. Sơ đồ liên kết

```
RegisterActivity ─┐
LoginActivity ────┼──> AuthProtocol ──> UserDirectory (UserStore)
ForgotPassword ───┤                 └──> SessionProtocol (SessionManager)
TwoFactorActivity ┘                            │
                                               ▼
NoteListActivity ──> NoteProtocol ──> NoteRepository (lọc theo ownerEmail)
NoteEditorActivity ┘
SettingsActivity ──> AuthProtocol (đổi 2FA / đăng xuất)
```

## 2. Các hợp đồng

| Interface | Trách nhiệm |
| --- | --- |
| `AuthProtocol` | Đăng ký, đăng nhập, xác thực 2FA, quên mật khẩu, truy cập phiên và danh bạ tài khoản. |
| `SessionProtocol` | Lưu/đọc phiên hiện tại: email, tên hiển thị, cờ ghi nhớ, đăng xuất. |
| `UserDirectory` | Tìm, kiểm tra tồn tại và lưu tài khoản. |
| `NoteProtocol` | Đọc/tìm/thêm/sửa/xóa ghi chú, luôn lọc theo `ownerEmail`. |

`AuthManager`, `SessionManager`, `UserStore`, `NoteRepository` lần lượt hiện thực
các interface trên. Có thể thay bằng backend thật (REST/JWT/Firebase) mà không
phải sửa UI.

## 3. Luồng xác thực

1. **Đăng ký** (`RegisterActivity`) → `AuthProtocol.register()` → lưu `User` vào
   `UserDirectory`. Email được chuẩn hóa chữ thường, kiểm tra trùng và định dạng.
2. **Đăng nhập** (`LoginActivity`) → `AuthProtocol.login()`.
   - Sai tài khoản/mật khẩu → trả `AuthResult.fail(...)`.
   - Tài khoản bật 2FA → trả `AuthResult.twoFactorRequired()` và mở
     `TwoFactorActivity`.
   - Hợp lệ → `SessionProtocol.saveSession(user, rememberMe)`.
3. **2FA** (`TwoFactorActivity`) → `AuthProtocol.verifyTwoFactor("123456")`.
4. **Phiên** → `SessionProtocol.getEmail()` là khóa liên kết tài khoản với ghi chú.
5. **Ghi chú** (`NoteListActivity`/`NoteEditorActivity`) → `NoteProtocol` với
   `ownerEmail = session.getEmail()`.
6. **Đăng xuất** → `SessionProtocol.logout()` và quay về `LoginActivity`.

## 4. Tài khoản demo

| Trường | Giá trị |
| --- | --- |
| Email | `demo@notes.app` |
| Mật khẩu | `123456` |
| 2FA | Tắt mặc định (bật trong Cài đặt) |
| Mã 2FA | `123456` |

Tài khoản được tạo tự động ở lần chạy đầu (`UserStore`) và có sẵn hai ghi chú mẫu.
Người dùng cũng có thể tạo tài khoản mới ở màn hình Đăng ký; tài khoản này được
lưu bền và đăng nhập được ngay.

## 5. Khóa lưu trữ cục bộ

| SharedPreferences | Khóa | Nội dung |
| --- | --- | --- |
| `users_store` | `users` | Danh sách tài khoản (JSON). |
| `session_prefs` | `email`, `display_name`, `remember_me` | Phiên đăng nhập. |
| `notes_store` | `notes` | Danh sách ghi chú + tệp đính kèm (JSON). |
| `theme_prefs` | `theme_mode`, `accent_color` | Giao diện sáng/tối và màu nhấn. |

## 6. Mở rộng

Khi nối backend, chỉ cần tạo lớp mới hiện thực `AuthProtocol` / `NoteProtocol`
(ví dụ `RemoteAuthManager`, `RemoteNoteRepository`) rồi đổi điểm khởi tạo trong
`AuthManager.get()` / `NoteRepository.get()`; toàn bộ UI giữ nguyên.
