<p align="center">
  <img src="app/src/main/res/mipmap-xxxhdpi/ic_launcher_round.webp" alt="Biểu tượng Lori" width="92">
</p>

# Lori

**Ứng dụng Android giúp người Việt tự học tiếng Anh qua từ vựng, ngữ pháp và hội thoại.** Tra từ ngay khi mất mạng, ôn theo chủ đề và thử dùng những từ vừa học trong một cuộc phỏng vấn bằng tiếng Anh.

| Từ vựng theo chủ đề | Ngữ pháp ở chế độ tối | Luyện hội thoại |
| :---: | :---: | :---: |
| <img src="docs/screenshots/topics.png" width="240" alt="Danh sách chủ đề từ vựng trong Lori"> | <img src="docs/screenshots/grammar.png" width="240" alt="Bảng so sánh trong bài học ngữ pháp"> | <img src="docs/screenshots/conversation.png" width="240" alt="Màn hình chọn tình huống hội thoại"> |

[Học với Lori](#học-với-lori) · [Kiến trúc](#kiến-trúc) · [Chạy ứng dụng](#chạy-ứng-dụng) · [Chạy dịch vụ](#chạy-dịch-vụ) · [Kiểm thử](#kiểm-thử)

## Học với Lori

Sau khi đăng nhập, bạn có thể tiếp tục học từ vựng và ngữ pháp khi mất kết nối. Lori lưu tiến độ làm bài trên thiết bị và đồng bộ khi có mạng trở lại.

| Nội dung | Bạn có thể làm gì? | Kết nối |
| --- | --- | --- |
| Từ điển | Tra hơn 118.000 mục từ, xem các nghĩa và nghe phát âm. | Ngoại tuyến |
| Từ vựng | Chọn một trong 67 chủ đề, chạm để lật thẻ, vuốt để chuyển từ và tự kiểm tra với 670 câu hỏi. | Ngoại tuyến |
| Ngữ pháp | Học 30 bài từ cơ bản đến nâng cao, đọc 90 ví dụ và luyện 300 câu hỏi. | Ngoại tuyến |
| Dịch thuật | Dịch văn bản giữa tiếng Anh và tiếng Việt theo cả hai chiều. | Trực tuyến |
| Tiến độ | Xem lịch học 30 ngày, theo dõi chuỗi ngày học và so sánh điểm kinh nghiệm trên bảng xếp hạng. | Cần mạng để cập nhật bảng xếp hạng |

Các số liệu trên lấy từ [cơ sở dữ liệu đi kèm ứng dụng](app/src/main/assets/databases/dictionary.db). Để nghe phát âm khi ngoại tuyến, thiết bị cần có sẵn giọng đọc tiếng Anh.

### Tính năng Premium

- **Luyện thi** với 7 phần của TOEIC và hai kỹ năng Nghe, Đọc của IELTS Academic. Bạn có thể làm bài có tính giờ, xem kết quả và đối chiếu từng đáp án.
- **Trợ lý tiếng Anh** giải thích câu, kiểm tra ngữ pháp và gợi ý bài luyện dựa trên kết quả học tập.
- **Hội thoại** cho phép bạn luyện qua tin nhắn trong 7 chế độ, từ gọi món đến phỏng vấn xin việc. Cuối buổi, bạn có thể xem góp ý và nghe lại các mẫu câu gợi ý.
- **Học từ qua ảnh** giúp bạn nhận diện đồ vật, xem tên tiếng Anh, phiên âm và nghĩa tiếng Việt, rồi lưu từ vào **Hồ sơ → Từ vựng của tôi**.

Các tính năng này cần kết nối mạng. Kết quả nhận diện ảnh phụ thuộc vào vật thể và góc chụp.

## Kiến trúc

```mermaid
flowchart LR
    A[Android] <--> R[(Room / SQLite)]
    A <-->|HTTPS| B[Spring Boot]
    B <--> P[(PostgreSQL)]
    B <--> C[(Redis)]
    B <-->|Yêu cầu có chữ ký| F[FastAPI]
```

| Thành phần | Vai trò |
| --- | --- |
| [Ứng dụng Android](app/src/main/) | Java và XML theo MVVM. Room lưu dữ liệu học, WorkManager đồng bộ tiến độ, Retrofit và OkHttp gọi API. |
| [Backend](backend/) | Spring Boot xử lý tài khoản, quyền Premium, tiến độ và bài thi. PostgreSQL lưu dữ liệu, Redis phục vụ bảng xếp hạng. |
| [Dịch vụ ngôn ngữ và hình ảnh](ai-service/) | FastAPI xử lý hội thoại, dịch, phân tích bài làm và nhận diện vật thể qua ONNX Runtime. Android gọi các chức năng này qua backend. |

## Chạy ứng dụng

Các lệnh bên dưới dùng PowerShell và bắt đầu tại thư mục gốc của dự án. Nếu đã có quyền truy cập một backend tương thích, bạn chỉ cần thiết lập phần Android.

1. Mở thư mục gốc trong Android Studio. Cài Android SDK 36.1 và JDK 21 cho Gradle. Ứng dụng dùng Java 17 và hỗ trợ Android 7.0 (API 24) trở lên.
2. Giữ dòng `sdk.dir` do Android Studio tạo trong `local.properties`. Thêm hai dòng dưới đây, thay từng giá trị mẫu (bao gồm cả dấu `<` và `>`) bằng giá trị của môi trường bạn sử dụng.

```properties
LORI_API_KEY=<giá trị API_KEY của backend>
GOOGLE_WEB_CLIENT_ID=<Web client ID trùng với GOOGLE_CLIENT_ID của backend>
```

3. Kết nối thiết bị hoặc mở máy ảo, sau đó build và cài bản debug.

```powershell
.\gradlew.bat :app:assembleDebug :app:installDebug
```

APK nằm tại `app/build/outputs/apk/debug/app-debug.apk`. Mở **Lori** và đăng nhập bằng email hoặc tài khoản Google. Lần đăng nhập đầu tiên cần có mạng.

**Khi dùng backend riêng**, đặt `BASE_URL` trong [app/build.gradle.kts](app/build.gradle.kts) trước khi build. Giá trị mặc định trỏ đến Render. URL phải dùng HTTPS, có dấu `/` ở cuối và tương thích với cấu hình chứng chỉ trong [RetrofitClient](app/src/main/java/com/example/lori/data/remote/RetrofitClient.java). Chạy backend ở `localhost:8080` sẽ không tự chuyển ứng dụng sang máy chủ đó.

**Nếu API trả về 403 ngay khi đăng nhập**, kiểm tra `LORI_API_KEY` và chứng chỉ ký APK. Chạy `.\gradlew.bat :app:signingReport`, lấy SHA-256 của đúng bản build, bỏ dấu hai chấm và chuyển thành chữ thường. Giá trị này phải khớp `APP_SIGNATURE` trên backend.

## Chạy dịch vụ

Dùng hai cửa sổ PowerShell riêng nếu chạy cả hai dịch vụ trên cùng máy. Đặt biến môi trường trong cửa sổ chạy từng dịch vụ hoặc trong cấu hình chạy của IDE. Giữ khóa truy cập ngoài Git. Chỉ cấu hình `AI_SERVICE_SHARED_SECRET` trên backend và dịch vụ Python.

### Backend

Chuẩn bị JDK 17, Maven, một cơ sở dữ liệu PostgreSQL và Redis. Dùng [backend/.env.example](backend/.env.example) để đối chiếu tên biến. Khi chạy trực tiếp bằng Maven, bạn cần nạp các biến vào môi trường của tiến trình.

| Biến môi trường | Giá trị cần thiết |
| --- | --- |
| `NEON_URL`, `NEON_USER`, `NEON_PASSWORD` | URL JDBC PostgreSQL, tên và mật khẩu người dùng có quyền chạy migration. Ví dụ URL cục bộ là `jdbc:postgresql://localhost:5432/lori`. |
| `SPRING_DATA_REDIS_URL` | URL kết nối Redis, chẳng hạn `redis://localhost:6379`. |
| `JWT_SECRET` | Khóa ngẫu nhiên riêng cho backend, dài tối thiểu 32 byte. |
| `API_KEY`, `APP_SIGNATURE` | Khóa và dấu vân tay chứng chỉ khớp với bản Android đang dùng. |
| `GOOGLE_CLIENT_ID` | Web client ID dùng cho đăng nhập Google. |
| `BREVO_API_KEY`, `MAIL_SENDER_EMAIL` | Khóa gửi thư và địa chỉ gửi đã xác minh trên Brevo. |
| `AI_SERVICE_BASE_URL`, `AI_SERVICE_SHARED_SECRET` | URL của dịch vụ Python, ví dụ `http://127.0.0.1:8000`, không có dấu `/` cuối. Khóa dùng chung dài ít nhất 32 ký tự và phải giống nhau ở hai dịch vụ. |

```powershell
Set-Location backend
mvn spring-boot:run
```

Khi khởi động, Flyway áp dụng các [migration](backend/src/main/resources/db/migration/). Kiểm tra trạng thái bằng `Invoke-RestMethod http://localhost:8080/actuator/health` ở cửa sổ khác. Cổng mặc định là `8080`, có thể đổi bằng `PORT`.

Cơ sở dữ liệu mới chưa có sẵn bộ đề thi. Thư mục [tools/exam-import](tools/exam-import/) chứa công cụ chuyển dữ liệu đề TOEIC và IELTS sang SQL và truy vấn kiểm tra sau khi nhập. Để thử API, xem bộ yêu cầu Postman cho [xác thực](postman/Lori-Auth.postman_collection.json) và [các chức năng của Lori](postman/Lori-API-v2.postman_collection.json).

### Dịch vụ ngôn ngữ và hình ảnh

Dùng **Python 3.12** theo [cấu hình của dự án](ai-service/.python-version). Các lệnh sau tạo môi trường ảo ngoài thư mục mã nguồn rồi cài dịch vụ và bộ kiểm thử. Nếu Python 3.12 được cài qua `uv`, thay dòng `py -3.12 -m venv $venv` bằng `& (uv python find 3.12) -m venv $venv`.

```powershell
Set-Location ai-service
$venv = Join-Path $env:LOCALAPPDATA 'Lori\venv'
py -3.12 -m venv $venv
$python = Join-Path $venv 'Scripts\python.exe'
& $python -m pip install -r requirements.txt -r requirements-dev.txt uvicorn
```

Đặt `AI_SERVICE_SHARED_SECRET` trùng với backend. Cấu hình mặc định `AI_PROVIDER=self_hosted` gọi dịch vụ mô hình trên Cloudflare và cần `CLOUDFLARE_ACCOUNT_ID` cùng `CLOUDFLARE_API_TOKEN`. Khi chỉ cần kiểm tra kết nối, `AI_PROVIDER=mock` trả lời bằng văn bản cố định nên không phù hợp để đánh giá nội dung hội thoại hoặc bài tập.

```powershell
& $python -m uvicorn main:app --host 127.0.0.1 --port 8000
```

Dùng `Invoke-RestMethod http://127.0.0.1:8000/` để xác nhận dịch vụ đã khởi động. Các đường dẫn `/ai/*` yêu cầu chữ ký từ backend, kể cả `/ai/health`.

## Kiểm thử

Chạy từ thư mục gốc. Bộ kiểm thử tích hợp backend dùng Testcontainers để khởi tạo PostgreSQL và Redis tạm thời, vì vậy cần bật Docker trước khi chạy Maven.

```powershell
.\gradlew.bat :app:testDebugUnitTest :app:lintDebug
Push-Location backend
mvn test
Pop-Location

$python = Join-Path $env:LOCALAPPDATA 'Lori\venv\Scripts\python.exe'
Push-Location ai-service
& $python -m pytest -q
Pop-Location
```

Để kiểm tra nâng cấp cơ sở dữ liệu và giao diện trên một thiết bị đã kết nối, thêm Android SDK Platform-Tools vào `PATH` rồi chạy nhóm sau.

```powershell
.\gradlew.bat :app:assembleDebug :app:assembleDebugAndroidTest
adb install -r app/build/outputs/apk/debug/app-debug.apk
adb install -r app/build/outputs/apk/androidTest/debug/app-debug-androidTest.apk
$classes = 'com.example.lori.data.local.AppDatabaseMigrationTest,com.example.lori.view.LearningLayoutTest'
adb shell am instrument -w -e class $classes com.example.lori.test/androidx.test.runner.AndroidJUnitRunner
```

[NetworkLayerTest](app/src/androidTest/java/com/example/lori/data/remote/NetworkLayerTest.java) gửi yêu cầu đăng ký tài khoản tới máy chủ đang cấu hình. Chỉ chạy nhóm này với backend dành cho kiểm thử.

## Trước khi phát hành

- Cấu hình khóa ký phát hành và cập nhật `APP_SIGNATURE` cho chứng chỉ tương ứng. Biến thể `release` hiện dùng khóa debug.
- Đặt `PAYMENT_MOCK_ENABLED=false` trên môi trường phát hành. [Cấu hình dev](backend/src/main/resources/application-dev.properties) mặc định bật thanh toán mô phỏng.
