# UAT Lori v1.5-rc2 — Tin nhắn mời, checklist và mẫu phản hồi

Tài liệu này dùng cho đợt thử nghiệm người dùng (UAT) của bản `1.5-rc2`, gồm 3 phần:
A. tin nhắn mời gửi tester; B. checklist 22 mục; C. mẫu phản hồi tester gửi lại.
Trang GitHub của file này (bảng ở mục B hiển thị gọn trên điện thoại) là `<LINK_CHECKLIST>` trong tin nhắn mời.
Phản hồi thô của tester (tin nhắn, ảnh, tên thật) lưu ngoài repo; kết quả tổng hợp ẩn danh (T1, T2…) nằm ở `INFRA.md` mục 52.

## A. Tin nhắn mời (thay các chỗ `<…>` rồi dán vào Zalo/Messenger)

Các chỗ cần thay: `<LINK_RELEASE>` (trang release v1.5-rc2), `<LINK_CHECKLIST>` (trang GitHub của chính file này), `<số>` (mã của tester, ví dụ 1 cho T1), `<HẠN>` (giờ hạn trả lời).

```text
Chào bạn! Mình đang làm Lori — app học tiếng Anh (học từ vựng, tra từ điển, luyện đề TOEIC/IELTS, có trợ lý AI). Bạn thử giúp mình bản dùng thử nhé, mất khoảng 45–60 phút, không cần làm một lèo.

CẦN CÓ: điện thoại Android 7.0 trở lên, có Internet (Wi-Fi hoặc 4G), nên có tai nghe/loa để thử phần nghe.

1. CÀI APP
- Mở link: <LINK_RELEASE> → kéo xuống mục "Assets" → bấm file Lori-v1.5-rc2.apk để tải.
- Khi máy hỏi, chọn "Vẫn tải xuống", rồi mở file vừa tải. Nếu máy báo chưa cho phép cài ứng dụng ngoài CH Play, bấm "Cài đặt" → bật "Cho phép từ nguồn này", rồi quay lại cài.
- Nếu Google Play Protect hiện cảnh báo, chọn "Cài đặt dù sao" (đây là bản thử nghiệm, chưa đưa lên CH Play). Tên nút có thể khác một chút tuỳ hãng máy.

2. TẠO TÀI KHOẢN THỬ (chỉ dùng cho đợt này, sẽ bị xoá sau khi thử xong)
- Tên hiển thị: Tester <số>
- Email: lori.uat.t<số>@example.com
- Mật khẩu: tự đặt, ít nhất 8 ký tự, nhớ lấy để đăng nhập lại.
- Đừng bấm nút "Tiếp tục với Google": bản thử này chưa mở đăng nhập Google, bạn dùng email như trên.

3. LÀM THEO CHECKLIST
- Mở <LINK_CHECKLIST>, làm mục B (22 mục A1 → J2) theo đúng thứ tự. Mỗi mục ghi Đạt / Không đạt / Bỏ qua kèm ghi chú ngắn.

4. LƯU Ý
- Theo báo cáo kiểm thử ngày 24/12/2026, Dịch thuật đã hoạt động ở cả hai chiều. Khi thử mục E2, hãy bật kết nối mạng.
- Trợ lý AI có thể trả lời sau vài giây đến khoảng nửa phút; nhận diện ảnh có thể lâu hơn. Cứ đợi, đừng bấm liên tục.
- Nếu app báo "Bạn thao tác quá nhiều lần", chờ 1–2 phút rồi thử lại.
- Nếu gặp lỗi: chụp màn hình và ghi lại bạn vừa bấm gì.

5. GỬI PHẢN HỒI
- Mình gửi mẫu phản hồi ở tin nhắn kế tiếp; bạn điền rồi gửi lại trước <HẠN> nhé. Cảm ơn bạn nhiều!
```

## B. Checklist (làm theo thứ tự)

Ghi chú tên nút/chữ đúng như trên màn hình app.

| Mã | Việc cần làm | Kết quả mong đợi |
|---|---|---|
| **A1** | Cài file APK, mở app lần đầu | Màn khởi động "Học tiếng Anh mỗi ngày", rồi 4 trang giới thiệu (có nút *Bỏ qua* / *Tiếp tục →*); đi hết/bỏ qua thì tới màn đăng nhập |
| **A2** | Tab *Đăng ký* → nhập Tên hiển thị, Email, Mật khẩu, Xác nhận mật khẩu → *Tạo tài khoản* | Vào được Trang chủ; thấy Tổng EXP, cấp (Lv) và streak |
| **B1** | *Tôi* → *Cài đặt* → *Đăng xuất*; sau đó đăng nhập lại bằng email + mật khẩu vừa tạo | Về màn đăng nhập; đăng nhập lại thành công, vào Trang chủ |
| **B2** | Ở màn đăng nhập, nhập **sai mật khẩu đúng 1 lần** (đừng thử nhiều lần: sai 5 lần liên tiếp bị khóa tạm 15 phút), rồi đăng nhập lại đúng | Sai: hiện "Email hoặc mật khẩu không đúng"; đúng: vào được app |
| **C1** | *Học tập* → tab *Từ vựng* → chọn 1 chủ đề → duyệt vài flashcard (chạm để lật, bấm biểu tượng loa nghe phát âm) | Thẻ lật được; có tiếng phát âm (nếu máy hỗ trợ) |
| **C2** | Ở flashcard bấm *Xem chi tiết từ* | Mở màn Chi tiết từ vựng, hiện đủ thông tin của từ |
| **D1** | Từ màn Chi tiết từ vựng bấm *Làm bài kiểm tra →*, trả lời hết các câu | Thấy điểm dạng x/y, số câu Đúng/Sai và giải thích từng câu |
| **E1** | Tab *Tra cứu* → *Từ điển* → gõ `apple` rồi mở một kết quả | Có danh sách kết quả tức thời; mở được chi tiết |
| **E2** | Tab *Tra cứu* → *Dịch thuật* → nhập một câu tiếng Anh → *Dịch ngay*. Đổi chiều rồi thử một câu tiếng Việt. | Ghi *Đạt* khi cả hai chiều trả bản dịch đúng ngôn ngữ và sát nghĩa. Nếu dịch vụ báo lỗi, ghi lại chiều dịch và thông báo. |
| **F1** | (Tài khoản chưa mua Premium) Tab *Đề thi* | Hiện "Nâng cấp Premium để mở khóa toàn bộ đề thi" và nút *Mở khóa để làm bài* |
| **F2** | Trang chủ → bấm thẻ *AI English Tutor* | Hộp thoại "Cần nâng cấp Premium"; bấm *Để sau* thì đóng được, không văng |
| **F3** | Mua Premium thử: tab *Tôi* → *Nâng cấp Premium* → chọn **Gói Năm** → *Thanh toán 399.000đ →* | Có ghi "Bản demo: không phát sinh giao dịch tiền thật"; xong hiện "Chào mừng Premium!"; bấm *Bắt đầu khám phá →* |
| **F4** | *Tôi* → *Cài đặt* → xem dòng *Gói Premium* | Hiện "Đang hoạt động" |
| **G1** | Tab *Đề thi* → chọn đề **TOEIC** → *Bắt đầu làm bài →* → làm khoảng **10 câu đầu** (nghe audio, xem ảnh) → *Nộp bài* → xác nhận | Audio phát được, ảnh hiện; hộp thoại "Nộp bài?" ghi đúng số câu đã trả lời (x/200); sau khi nộp hiện màn kết quả có điểm dạng x/990 |
| **G2** | Về tab *Đề thi* → tab *🕘 Lịch sử* | Thấy bài vừa nộp |
| **H1** | *AI English Tutor* → *Hỏi đáp tự do* → hỏi AI **5 câu** (gợi ý bên dưới) | Mỗi câu được trả lời; nội dung hợp lý, đúng chủ đề tiếng Anh |
| **H2** | *AI English Tutor* → *Phân tích câu* → nhập `She don't like coffee in the morning.` → *Kiểm tra ngay* | Hiện CÂU GỐC, CÂU ĐÚNG và GIẢI THÍCH |
| **H3** | *AI English Tutor* → *Nhận diện ảnh* → cho phép camera, chụp 1 vật quen thuộc (cốc, chai nước, ghế, laptop, sách…) — hoặc bấm *Thư viện* chọn ảnh có sẵn | Hiện khung quanh vật thể và danh sách từ tiếng Anh; có nút *Lưu cả N từ vào Từ vựng của tôi*. Nếu "Không nhận ra vật nào trong ảnh" thì ghi lại vật bạn chụp |
| **H4** | *AI English Tutor* → *Hồ sơ năng lực của bạn* | Hiện TRÌNH ĐỘ ƯỚC TÍNH, ĐIỂM MẠNH, ĐIỂM CẦN CẢI THIỆN (ít dữ liệu thì có thể hiện câu "Chưa có chủ đề nào đạt mức thành thạo…" hoặc "Chưa phát hiện điểm yếu nào…"), không báo lỗi |
| **I1** | Tab *Tôi* → *Bảng xếp hạng*; thử 3 tab *Toàn thời gian* / *Tuần này* / *Tháng này* | Thấy bảng xếp hạng và dòng "Vị trí của bạn" có số EXP lớn hơn 0 |
| **J1** | Bật **chế độ máy bay**. Thấy dải "Bạn đang offline…". Tra 1 từ trong *Từ điển*, rồi làm **1 bài kiểm tra từ vựng của một chủ đề KHÁC mục D1** cho đến hết (*Học tập* → *Từ vựng* → chủ đề khác → mở một từ → *Xem chi tiết từ* → *Làm bài kiểm tra →*) | Từ điển và bài kiểm tra vẫn dùng được khi không có mạng |
| **J2** | **Tắt chế độ máy bay** (có mạng lại) → về tab *Trang chủ*, đợi vài giây → vào lại *Bảng xếp hạng* | Tổng EXP ở Trang chủ tăng (có thể hiện "+… EXP"); điểm trên Bảng xếp hạng tăng theo |

**Gợi ý 5 câu hỏi cho H1** (có thể tự hỏi câu khác về tiếng Anh):
1. What is the difference between "affect" and "effect"?
2. When do we use the present perfect tense?
3. Give me three synonyms of "happy".
4. Is "I am agree" correct?
5. How do I use "although" in a sentence?

## C. Mẫu phản hồi (tester copy, điền rồi gửi lại)

```
Mã tester: T_
Máy: (hãng + đời máy)      Android: (số phiên bản)
Mạng khi thử: Wi-Fi / 4G

A1: Đạt / Không đạt / Bỏ qua — ghi chú:
A2:
B1:
B2:
C1:
C2:
D1:
E1:
E2:
F1:
F2:
F3:
F4:
G1:
G2:
H1: (số câu trả lời hợp lý / 5):
H2:
H3: (vật đã chụp):
H4:
I1:
J1:
J2:

LỖI GẶP PHẢI (mỗi lỗi một khối, kèm ảnh chụp màn hình):
- Mục:
- Các bước đã làm:
- Kết quả thấy:
- Kết quả mong đợi:

CHẤM ĐIỂM (1 = rất tệ, 5 = rất tốt):
- Dễ dùng:
- Tốc độ:
- Giao diện:
- AI hữu ích:

Điều thích nhất:
Điều khó chịu nhất:
Bạn có dùng app này thật không? Vì sao:
Góp ý thêm:
```
