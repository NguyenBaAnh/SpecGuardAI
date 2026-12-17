# Phase 05 – Business process (v1.1)

BUSINESS_PROCESS_SPECIFICATION.docx: đặc tả nghiệp vụ, 7 Activity Diagram dạng swimlane theo cột và 7 sơ đồ BPMN.

activity/: mỗi BP có PNG (chèn báo cáo), SVG (vector), DRAWIO (chỉnh sửa trong diagrams.net), DOT (logic gốc, không chứa bố cục swimlane). Mở file .drawio để chỉnh cột, hành động và mũi tên. Mở SVG/PNG để xem bố cục đã kết xuất.

bpmn/: BPMN 2.0 XML (.bpmn), DOT và PNG minh họa, giữ nguyên bản 1.0. XML có DI, mô hình không thực thi; có thể mở bằng trình mô hình hóa BPMN tương thích. Kết xuất BPMN DOT: `dot -Tpng BP-01.dot -o BP-01.png`.

Không ghi Git, không tự chạy mã AI. FR-29 (nhãn vùng ảnh hưởng) thuộc P1, không phải yêu cầu nghiệm thu MVP.
