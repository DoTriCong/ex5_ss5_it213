# Bài 5 — CRM Support Agent

## 1. Bối cảnh và giải pháp chịu lỗi

`CrmSupportController` nhận tin nhắn cùng `conversationId`. `ConversationMemory` lưu Customer ID theo từng cuộc hội thoại, do đó khách hàng chỉ cần cung cấp danh tính một lần. Nếu chưa có danh tính, API không gọi CRM hay cập nhật hóa đơn mà trả lời yêu cầu cung cấp mã khách hàng/số điện thoại.

Hai tool trả về DTO có cờ `success` và thông điệp nghiệp vụ thay vì ném exception. Tool áp dụng voucher kiểm tra đầy đủ: request hợp lệ, hóa đơn tồn tại, chưa thanh toán, chưa có voucher, voucher thuộc khách hàng của hóa đơn và còn hạn. Việc cập nhật được đồng bộ hóa để tránh hai yêu cầu cùng áp voucher.

## 2. ASCII Flow Diagram

```text
[Khách hàng: "Áp dụng mã tốt nhất vào HD999"]
                         |
                         v
              [POST /api/crm-support/chat]
                         |
                         v
      [ChatMemory theo conversationId có Customer ID?]
               | không                         | có / vừa trích xuất KHxxx
               v                               v
 [Yêu cầu mã KH hoặc SĐT]              [Tool 1: getCustomerVouchers]
                                               |
                              lỗi / rỗng <-----+-----> [Danh sách voucher còn hạn]
                                  |                         |
                                  v                         v
                         [Trả lời lỗi an toàn]     [Chọn % giảm cao nhất]
                                                            |
                                                            v
                                      [Tool 2: applyVoucherToInvoice]
                                                            |
                         lỗi nghiệp vụ <----------+---------> [Cập nhật invoice DB]
                               |                                  |
                               v                                  v
                     [AI trả lời lý do lỗi]       [AI tổng hợp câu trả lời thành công]
```

## 3. API thử nghiệm

```http
POST /api/crm-support/chat
Content-Type: application/json

{"conversationId":"chat-01","message":"Tôi là KH888, áp dụng mã giảm tốt nhất vào HD999"}
```

Kết quả thành công dùng `VIP20`. Gửi lại yêu cầu cho cùng hóa đơn trả về thông báo hóa đơn đã có voucher, không làm hỏng ứng dụng.

## 4. Tool chaining với Spring AI

Hai phương thức trong `CrmVoucherTools` dùng `@Tool`, kèm mô tả để model hiểu điều kiện và tham số. Khi được đăng ký vào `ChatClient` qua `.tools(crmVoucherTools)`, Spring AI tự tạo schema từ các record request/response. Model gọi `getCustomerVouchers`, nhận JSON kết quả trong lịch sử tool, so sánh `discountPercent`, rồi phát một tool call tiếp theo tới `applyVoucherToInvoice` với `invoiceId` từ tin nhắn và `voucherCode` đã chọn.

Controller minh họa rõ đường đi này bằng cách điều phối tường minh để bài chạy được ngay cả khi không cấu hình API key. Trong môi trường production, thay phần điều phối bằng `ChatClient.prompt().advisors(memoryAdvisor).tools(crmVoucherTools).user(message).call()`; `MessageChatMemoryAdvisor` nhận `conversationId` động. Dù model chọn tool, mọi quy tắc quan trọng vẫn nằm ở Java tools, nên tool call sai hoặc dữ liệu cũ chỉ nhận thông báo lỗi nghiệp vụ an toàn.
