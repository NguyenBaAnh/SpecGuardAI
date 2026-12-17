# Demo: Withdrawal boundary
Mã spec: SPEC-WALLET. Tiêu đề: Withdrawal. Mô tả: số dư không âm; số tiền rút là số nguyên dương; cho phép rút toàn bộ số dư; không cho phép vượt quá số dư.
- AC-01: Với balance=100 và amount=100, kết quả remaining=0.
- AC-02: Với balance=100 và amount=60, kết quả remaining=40.
- AC-03: Nếu amount>balance hoặc amount<=0 hoặc balance<0, ném IllegalArgumentException.

Hợp đồng Java: demo.Withdrawal.remaining(int balance, int amount) : int.
Precondition cho nhánh thành công: balance >= 0 && amount > 0 && amount <= balance.
Postcondition: result == balance - amount, result >= 0. Method không thay đổi trạng thái.
Bản head đổi amount > balance thành amount >= balance. Điều này vi phạm AC-01.
Test có sẵn chỉ kiểm tra amount=60,101,0; cả base/head dự kiến pass, nhưng bỏ sót AC-01.
Test xác nhận do người viết (không phải output Gemini):
    @Test void withdrawFullBalance() {
        assertEquals(0, Withdrawal.remaining(100, 100));
    }
Sau khi thêm test thủ công, base dự kiến pass, head dự kiến fail. Chỉ chạy mã đã đọc và tin cậy trong kho demo của mình; không chạy tự động code do AI đề xuất.
