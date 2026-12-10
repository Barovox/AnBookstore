# An Bookstore

Web bán sách trực tuyến – đồ án môn Web Application Development.

## 1. Giới thiệu
Khách hàng tìm sách, đặt hàng, đánh giá; quản lý cập nhật kho; admin quản lý người dùng và xem báo cáo.

## 2. Thành viên và vai trò
| Thành viên | Phụ trách |
|---|---|
| Người 1 | Khung project, Auth, User, Admin, Báo cáo |
| Người 2 | Catalog, Review, Database |
| Người 3 | Cart, Order, Gợi ý sách, Giao diện chung |

## 3. Công nghệ
Java 17 · Spring Boot 3.5.7 · Spring Security · Thymeleaf · Bootstrap 5 · PostgreSQL 16 · Flyway · Apache POI · Chart.js 4

## 4. Yêu cầu cài đặt
- JDK 17+
- Maven 3.9+ (hoặc Maven có sẵn trong IntelliJ)
- PostgreSQL 14+ hoặc Docker

## 5. Cài đặt
```bash
cp .env.example .env        # rồi sửa DB_PASSWORD và các mật khẩu test
docker compose up -d db     # chạy PostgreSQL bằng Docker
```

## 6. Biến môi trường
Xem `.env.example`. Bắt buộc: `DB_URL`, `DB_USERNAME`, `DB_PASSWORD`.

## 7. Chạy local
```bash
cd backend
mvn spring-boot:run
```
Mở http://localhost:8080

## 8. Chạy test
```bash
cd backend
mvn test
```

## 9. Hạn chế đã biết
(cập nhật cuối dự án)

## 10. Link demo
(cập nhật sau khi deploy Render)

## 11. Tài khoản test
| Vai trò | Email | Mật khẩu |
|---|---|---|
| Admin | admin@test.com | Admin123! |
| Manager | manager@test.com | Manager123! |
| Customer | customer@test.com | Customer123! |

## 12. Ảnh chụp màn hình
(cập nhật cuối dự án)
