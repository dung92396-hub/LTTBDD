# Giao thức liên kết – Sổ Tay Nâu

Tài liệu này mô tả **protocol** (hợp đồng) dùng để liên kết các màn hình UI với
tầng dữ liệu trong ứng dụng. Mọi màn hình chỉ làm việc qua interface trong gói
`com.example.notesapp.domain`, không phụ thuộc trực tiếp vào lớp lưu trữ.

## 1. Cấu trúc gói

```
com.example.notesapp
├── App.java
├── domain/                  Hợp đồng (không phụ thuộc Android UI)
│   ├── auth/                AuthProtocol, AuthResult, SessionProtocol, UserDirectory
│   └── note/                NoteProtocol
├── data/                    Hiện thực dữ liệu / chức năng
│   ├── model/               Note, User, Attachment
│   ├── auth/                AuthManager
│   └── local/               UserStore, SessionManager, NoteRepository
│       └── room/            AppDatabase, UserDao, NoteDao, Converters
├── ui/                      Giao diện
│   ├── MainActivity         Host nhiều fragment (Notes / Settings) + BottomNavigationView
│   ├── auth/                AuthActivity + Login/Register/ForgotPassword/TwoFactor fragment
│   ├── notes/               NoteListFragment, NoteEditorFragment, NoteEditorActivity + widget/
│   ├── settings/            SettingsFragment
│   ├── common/              Navigation
│   └── theme/               ThemeManager, WindowChrome, NotePalette, ColorUtils
└── util/                    Tiện ích nền tảng (FileUtils)
```

## 2. Sơ đồ liên kết

```
AuthActivity (host)
├── LoginFragment ────┐
├── RegisterFragment ─┼──> AuthProtocol ──> UserDirectory (UserStore)
├── ForgotPassword ───┤                └──> SessionProtocol (SessionManager)
└── TwoFactorFragment ┘                         │
                                                ▼
MainActivity (host)
├── NoteListFragment ──> NoteProtocol ──> NoteRepository (lọc theo ownerEmail)
└── SettingsFragment ──> AuthProtocol (đổi 2FA / đăng xuất)

NoteEditorActivity ──> NoteEditorFragment ──> NoteProtocol
```

## 3. Các hợp đồng

| Interface | Trách nhiệm |
| --- | --- |
| `AuthProtocol` | Đăng ký, đăng nhập (mật khẩu hoặc Google/Facebook mô phỏng), xác thực 2FA, quên mật khẩu, đổi 2FA, truy cập phiên và danh bạ tài khoản. |
| `SessionProtocol` | Lưu/đọc phiên hiện tại: email, tên hiển thị, cờ ghi nhớ, đăng xuất. |
| `UserDirectory` | Tìm, kiểm tra tồn tại và lưu tài khoản. |
| `NoteProtocol` | Đọc/tìm/thêm/sửa/xóa ghi chú, luôn lọc theo `ownerEmail`. |

`AuthManager` (data/auth) và `SessionManager`, `UserStore`, `NoteRepository`
(data/local) lần lượt hiện thực các interface trên. Có thể thay bằng backend
thật (REST/JWT/Firebase) mà không phải sửa UI.

## 4. Luồng xác thực

1. **Đăng ký** (`RegisterFragment`) → `AuthProtocol.register()` → lưu `User` vào
   `UserDirectory`. Email được chuẩn hóa chữ thường, kiểm tra trùng và định dạng.
2. **Đăng nhập** (`LoginFragment`) → `AuthProtocol.login(email, password, rememberMe)`.
   - Sai tài khoản/mật khẩu → trả `AuthResult.fail(...)`.
   - Tài khoản bật 2FA → trả `AuthResult.twoFactorRequired()`; `AuthManager` giữ
     tạm người dùng + cờ ghi nhớ, `AuthActivity` mở `TwoFactorFragment`.
   - Hợp lệ → `AuthManager` tự gọi `SessionProtocol.saveSession(user, rememberMe)`.
3. **2FA** (`TwoFactorFragment`) → `AuthProtocol.verifyTwoFactor("123456")`;
   thành công thì `AuthManager` lưu phiên với cờ ghi nhớ đã giữ tạm.
4. **Đăng nhập mạng xã hội** (`LoginFragment`) → `AuthProtocol.loginWithProvider(provider, email, displayName, rememberMe)`.
   - `provider` là `AuthProtocol.PROVIDER_GOOGLE` hoặc `PROVIDER_FACEBOOK`.
   - Tài khoản mô phỏng được tạo tự động ở lần đầu và dùng chung phiên/ghi chú như đăng nhập thường.
5. **Phiên** → `SessionProtocol.getEmail()` là khóa liên kết tài khoản với ghi chú.
6. **Ghi chú** (`NoteListFragment`/`NoteEditorFragment`) → `NoteProtocol` với
   `ownerEmail = session.getEmail()`.
7. **Đăng xuất** → `SessionProtocol.logout()` và quay về `AuthActivity`.

## 5. Tài khoản demo

| Trường | Giá trị |
| --- | --- |
| Email | `demo@notes.app` |
| Mật khẩu | `123456` |
| 2FA | Tắt mặc định (bật trong Cài đặt) |
| Mã 2FA | `123456` |

Tài khoản được tạo tự động ở lần chạy đầu (`UserStore`) và có sẵn hai ghi chú mẫu.
Người dùng cũng có thể tạo tài khoản mới ở màn hình Đăng ký; tài khoản này được
lưu bền và đăng nhập được ngay.

## 6. Lưu trữ cục bộ

Tài khoản và ghi chú được lưu trong Room database `notes-app.db`
(`AppDatabase`, phiên bản 1):

| Bảng | Khóa chính | Nội dung |
| --- | --- | --- |
| `users` | `email` | Tài khoản: tên hiển thị, mật khẩu, cờ 2FA. |
| `notes` | `id` | Ghi chú + tệp đính kèm (index `ownerEmail`). |

`UserStore` và `NoteRepository` tự migrate dữ liệu JSON cũ từ
SharedPreferences sang Room trong lần chạy đầu tiên.

SharedPreferences vẫn được dùng cho dữ liệu phiên và giao diện:

| SharedPreferences | Khóa | Nội dung |
| --- | --- | --- |
| `session_prefs` | `email`, `display_name`, `remember_me` | Phiên đăng nhập. |
| `theme_prefs` | `theme_mode`, `accent_color` | Giao diện sáng/tối và màu nhấn. |
| `users_store` | `users`, `seed_version`, `room_migrated` | Dữ liệu JSON cũ + cờ migrate/seed. |
| `notes_store` | `notes`, `room_migrated`, `room_initialized` | Dữ liệu JSON cũ + cờ migrate/seed. |

## 7. Mở rộng

Khi nối backend, chỉ cần tạo lớp mới hiện thực `AuthProtocol` / `NoteProtocol`
(ví dụ `RemoteAuthManager`, `RemoteNoteRepository`) rồi đổi điểm khởi tạo trong
`AuthManager.get()` / `NoteRepository.get()`; toàn bộ UI giữ nguyên.
