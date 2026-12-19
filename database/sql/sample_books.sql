-- 50 real books published by NXB Kim Dong (Kim Dong Publishing House).
-- Source: public product feed of the publisher's own store, https://nxbkimdong.com.vn (read on 2026-12-12).
-- Title, ISBN, authors, page count, format, weight and cover price come from that feed;
-- the link after each book is its product page.
-- Not in the feed, so left NULL: publication date. Descriptions are not copied (copyright).
-- Cover images: small copies (max 420 px) of the covers on each product page, stored in
-- backend/src/main/resources/static/images/covers/<isbn>.jpg for this class project only;
-- the covers remain the property of NXB Kim Dong.
-- Stock (20 copies, reorder level 5) is a demo value for this shop, not publisher data.
--
-- Load after the app has started once (Flyway creates the tables):
--   psql -U bookstore -d bookstore -f database/sql/sample_books.sql
-- Safe to run more than once: existing ISBNs are skipped.

BEGIN;
SET LOCAL search_path TO bookstore;

CREATE TEMP TABLE seed_book (
    isbn TEXT PRIMARY KEY, title TEXT, category TEXT, pages INT, format TEXT, price NUMERIC, weight INT
) ON COMMIT DROP;
INSERT INTO seed_book VALUES
    ('978-604-2-25496-0', 'Truyện Kiều', 'Văn học Việt Nam', 188, 'Paperback', 40000, 185), -- https://nxbkimdong.com.vn/truyen-kieu-26
    ('978-604-2-14735-4', 'Thơ Nguyễn Khuyến', 'Văn học Việt Nam', 172, 'Paperback', 38000, 180), -- https://nxbkimdong.com.vn/tho-nguyen-khuyen-26
    ('978-604-2-25808-1', 'Đất rừng phương Nam', 'Văn học Việt Nam', 340, 'Paperback', 81000, 355), -- https://nxbkimdong.com.vn/dat-rung-phuong-nam-26-1
    ('978-604-2-10670-2', 'Gió lạnh đầu mùa', 'Văn học Việt Nam', 204, 'Paperback', 44000, 200), -- https://nxbkimdong.com.vn/gio-lanh-dau-mua-26
    ('978-604-2-10669-6', 'Truyện ngắn Nam Cao', 'Văn học Việt Nam', 208, 'Paperback', 55000, 200), -- https://nxbkimdong.com.vn/truyen-ngan-nam-cao-26
    ('978-604-2-13809-3', 'Hà Nội băm sáu phố phường', 'Văn học Việt Nam', 92, 'Paperback', 30000, 100), -- https://nxbkimdong.com.vn/ha-noi-bam-sau-pho-phuong-26
    ('978-604-2-42282-6', 'Lều chõng - Việc làng', 'Văn học Việt Nam', 460, 'Paperback', 155000, 535), -- https://nxbkimdong.com.vn/leu-chong-viec-lang
    ('978-604-2-42281-9', 'Cạm bẫy người - Kỹ nghệ lấy Tây - Cơm thầy cơm cô', 'Văn học Việt Nam', 308, 'Paperback', 115000, 370), -- https://nxbkimdong.com.vn/cam-bay-nguoi-ky-nghe-lay-tay-com-thay-com-co
    ('978-604-2-31149-6', 'Thơ hay viết cho thiếu nhi - Góc sân và khoảng trời', 'Văn học Việt Nam', 68, 'Paperback', 60000, 155), -- https://nxbkimdong.com.vn/tho-hay-viet-cho-thieu-nhi-goc-san-va-khoang-troi-26
    ('978-604-2-42170-6', 'Tôi đã trở thành nhà văn như thế nào', 'Văn học Việt Nam', 172, 'Paperback', 55000, 190), -- https://nxbkimdong.com.vn/toi-da-tro-thanh-nha-van-nhu-the-nao
    ('978-604-2-39983-8', 'Xung kích', 'Văn học Việt Nam', 176, 'Paperback', 60000, 185), -- https://nxbkimdong.com.vn/xung-kich
    ('978-604-2-24747-4', 'Xóm Bờ Giậu', 'Văn học Việt Nam', 108, 'Hardcover', 145000, 515), -- https://nxbkimdong.com.vn/xom-bo-giau-26
    ('978-604-2-37886-4', 'Mùa tiểu học cuối cùng', 'Văn học Việt Nam', 224, 'Paperback', 60000, 235), -- https://nxbkimdong.com.vn/mua-tieu-hoc-cuoi-cung-26
    ('978-604-2-42572-8', 'Có một con chó bay qua nóc nhà', 'Văn học Việt Nam', 132, 'Paperback', 135000, 340), -- https://nxbkimdong.com.vn/co-mot-con-cho-bay-qua-noc-nha
    ('978-604-2-31254-7', 'Ông già và biển cả', 'Văn học nước ngoài', 144, 'Paperback', 45000, 145), -- https://nxbkimdong.com.vn/ong-gia-va-bien-ca-26
    ('978-604-2-24743-6', 'Không gia đình', 'Văn học nước ngoài', 464, 'Paperback', 150000, 470), -- https://nxbkimdong.com.vn/khong-gia-dinh-26
    ('978-604-2-24745-0', 'Hai vạn dặm dưới biển', 'Văn học nước ngoài', 452, 'Paperback', 99000, 420), -- https://nxbkimdong.com.vn/hai-van-dam-duoi-bien-26
    ('978-604-2-35413-4', 'Hoàng tử bé', 'Văn học nước ngoài', 112, 'Paperback', 35000, 115), -- https://nxbkimdong.com.vn/hoang-tu-be-2026
    ('978-604-2-28221-5', 'Thép đã tôi thế đấy', 'Văn học nước ngoài', 472, 'Paperback', 150000, 675), -- https://nxbkimdong.com.vn/thep-da-toi-the-day-26
    ('978-604-2-35422-6', 'Túp lều bác Tôm', 'Văn học nước ngoài', 496, 'Paperback', 99000, 460), -- https://nxbkimdong.com.vn/tup-leu-bac-tom-26
    ('978-604-2-22157-3', 'Truyện ngắn Lỗ Tấn', 'Văn học nước ngoài', 292, 'Paperback', 60000, 275), -- https://nxbkimdong.com.vn/truyen-ngan-lo-tan-26
    ('978-604-2-42432-5', 'Tiếng gọi nơi hoang dã', 'Văn học nước ngoài', 112, 'Hardcover', 145000, 510), -- https://nxbkimdong.com.vn/tieng-goi-noi-hoang-da-van-chuong-tinh-tuyen
    ('978-604-2-01107-5', 'Charlie và nhà máy sôcôla', 'Văn học nước ngoài', 224, 'Paperback', 60000, 225), -- https://nxbkimdong.com.vn/charlie-va-nha-may-socola-26
    ('978-604-2-37187-2', 'Cô bé Matilda', 'Văn học nước ngoài', 244, 'Paperback', 60000, 240), -- https://nxbkimdong.com.vn/co-be-matilda-26
    ('978-604-2-31196-0', 'Bác Fox tuyệt vời', 'Văn học nước ngoài', 108, 'Paperback', 30000, 120), -- https://nxbkimdong.com.vn/bac-fox-tuyet-voi-1
    ('978-604-2-37996-0', 'Những ngày thứ Ba với thầy Morrie', 'Văn học nước ngoài', 240, 'Paperback', 75000, 275), -- https://nxbkimdong.com.vn/nhung-ngay-thu-ba-voi-thay-morrie-26
    ('978-604-2-41828-7', 'Công chúa nhỏ', 'Văn học nước ngoài', 336, 'Paperback', 85000, 310), -- https://nxbkimdong.com.vn/cong-chua-nho-26
    ('978-604-2-35455-4', 'Hoàng tử nhỏ và chú bé nghèo khổ', 'Văn học nước ngoài', 124, 'Paperback', 35000, 130), -- https://nxbkimdong.com.vn/hoang-tu-nho-va-chu-be-ngheo-kho-26
    ('978-604-2-08423-9', 'Hachiko - chú chó đợi chờ', 'Văn học nước ngoài', 152, 'Paperback', 60000, 190), -- https://nxbkimdong.com.vn/hachiko-chu-cho-doi-cho-26
    ('978-604-2-42429-5', 'Con đầm pích', 'Văn học nước ngoài', 64, 'Hardcover', 105000, 395), -- https://nxbkimdong.com.vn/con-dam-pich
    ('978-604-2-41846-1', 'Vụ án Charles Dexter Ward', 'Văn học nước ngoài', 220, 'Paperback', 80000, 275), -- https://nxbkimdong.com.vn/vu-an-charles-dexter-ward
    ('978-604-2-41849-2', 'Chuyện bên dòng Hô Lan', 'Văn học nước ngoài', 248, 'Paperback', 90000, 305), -- https://nxbkimdong.com.vn/chuyen-ben-dong-ho-lan
    ('978-604-2-41848-5', 'Chuyện đời Ngưu Thiên Tứ', 'Văn học nước ngoài', 256, 'Paperback', 90000, 315), -- https://nxbkimdong.com.vn/chuyen-doi-nguu-thien-tu
    ('978-604-2-24784-9', 'Việt Nam sử lược - Bản đặc biệt', 'Lịch sử - truyền thống', 620, 'Hardcover', 250000, 1155), -- https://nxbkimdong.com.vn/viet-nam-su-luoc-ban-dac-biet-26
    ('978-604-2-41823-2', 'Các triều đại Việt Nam', 'Lịch sử - truyền thống', 384, 'Paperback', 120000, 425), -- https://nxbkimdong.com.vn/cac-trieu-dai-viet-nam
    ('978-604-2-36257-3', 'Lược sử nước Việt bằng tranh', 'Lịch sử - truyền thống', 96, 'Paperback', 140000, 370), -- https://nxbkimdong.com.vn/luoc-su-nuoc-viet-bang-tranh-26
    ('978-604-2-03481-4', 'Tranh truyện lịch sử Việt Nam - An Dương Vương', 'Lịch sử - truyền thống', 32, 'Paperback', 20000, 100), -- https://nxbkimdong.com.vn/tranh-truyen-lich-su-viet-nam-an-duong-vuong-26
    ('978-604-2-23305-7', 'Tranh truyện lịch sử Việt Nam - Trần Quốc Toản', 'Lịch sử - truyền thống', 32, 'Paperback', 20000, 100), -- https://nxbkimdong.com.vn/tranh-truyen-lich-su-viet-nam-tran-quoc-toan-26
    ('978-604-2-03488-3', 'Tranh truyện lịch sử Việt Nam - Lý Thường Kiệt', 'Lịch sử - truyền thống', 32, 'Paperback', 20000, 100), -- https://nxbkimdong.com.vn/tranh-truyen-lich-su-viet-nam-ly-thuong-kiet-26
    ('978-604-2-26365-8', 'Lịch sử nước ta', 'Lịch sử - truyền thống', 76, 'Paperback', 89000, 235), -- https://nxbkimdong.com.vn/lich-su-nuoc-ta-26
    ('978-604-2-36841-4', 'Cuốn sách lớn đầu tiên của tớ - Đại dương', 'Kiến thức - khoa học', 128, 'Hardcover', 150000, 480), -- https://nxbkimdong.com.vn/cuon-sach-lon-dau-tien-cua-to-dai-duong-26
    ('978-604-2-36835-3', 'Cuốn sách lớn đầu tiên của tớ - Vũ trụ', 'Kiến thức - khoa học', 128, 'Hardcover', 150000, 480), -- https://nxbkimdong.com.vn/cuon-sach-lon-dau-tien-cua-to-vu-tru-26
    ('978-604-2-03328-2', 'Mười vạn câu hỏi vì sao - Bí ẩn cơ thể người', 'Kiến thức - khoa học', 140, 'Paperback', 45000, 185), -- https://nxbkimdong.com.vn/muoi-van-cau-hoi-vi-sao-bi-an-co-the-nguoi-2
    ('978-604-2-37051-6', 'Thành công kí sự của Kira - Tiền đẻ ra tiền', 'Kiến thức - khoa học', 196, 'Paperback', 50000, 225), -- https://nxbkimdong.com.vn/thanh-cong-ki-su-cua-kira-tien-de-ra-tien-26
    ('978-604-2-42085-3', 'Bớt cầu toàn đời nhẹ thênh thang', 'Kiến thức - khoa học', 408, 'Paperback', 120000, 440), -- https://nxbkimdong.com.vn/bot-cau-toan-doi-nhe-thenh-thang
    ('978-604-2-25065-8', 'Doraemon học tập - Sinh vật học', 'Kiến thức - khoa học', 224, 'Paperback', 45000, 175), -- https://nxbkimdong.com.vn/doraemon-hoc-tap-sinh-vat-hoc-26
    ('978-604-2-05497-3', 'Doraemon Tranh truyện màu - Năm 2112 Doraemon ra đời', 'Manga - comic', 128, 'Paperback', 30000, 120), -- https://nxbkimdong.com.vn/doraemon-tranh-truyen-mau-nam-2112-doraemon-ra-doi-26
    ('978-604-2-39521-2', 'Tuyển tập kiệt tác Fujiko F Fujio - F The Best', 'Manga - comic', 668, 'Paperback', 200000, 825), -- https://nxbkimdong.com.vn/tuyen-tap-kiet-tac-fujiko-f-fujio-f-the-best-26
    ('978-604-2-33225-5', 'One Piece - Bếp chiến Sanji', 'Manga - comic', 232, 'Paperback', 35000, 155), -- https://nxbkimdong.com.vn/one-piece-bep-chien-sanji-26
    ('978-604-2-26038-1', 'Dragon Ball Z Anime Comics - "F" hồi sinh', 'Manga - comic', 360, 'Paperback', 120000, 285); -- https://nxbkimdong.com.vn/dragon-ball-z-anime-comics-f-hoi-sinh-26

-- The app shows authors as first_name + ' ' + last_name, so names are split in printed order.
CREATE TEMP TABLE seed_author (
    isbn TEXT, author_order INT, first_name TEXT, last_name TEXT, contribution TEXT
) ON COMMIT DROP;
INSERT INTO seed_author VALUES
    ('978-604-2-25496-0', 1, 'Nguyễn', 'Du', 'Author'),
    ('978-604-2-14735-4', 1, 'Nguyễn', 'Khuyến', 'Author'),
    ('978-604-2-25808-1', 1, 'Đoàn', 'Giỏi', 'Author'),
    ('978-604-2-10670-2', 1, 'Thạch', 'Lam', 'Author'),
    ('978-604-2-10669-6', 1, 'Nam', 'Cao', 'Author'),
    ('978-604-2-13809-3', 1, 'Thạch', 'Lam', 'Author'),
    ('978-604-2-42282-6', 1, 'Ngô', 'Tất Tố', 'Author'),
    ('978-604-2-42281-9', 1, 'Vũ', 'Trọng Phụng', 'Author'),
    ('978-604-2-31149-6', 1, 'Trần', 'Đăng Khoa', 'Author'),
    ('978-604-2-42170-6', 1, 'Phùng', 'Quán', 'Author'),
    ('978-604-2-39983-8', 1, 'Nguyễn', 'Đình Thi', 'Author'),
    ('978-604-2-24747-4', 1, 'Trần', 'Đức Tiến', 'Author'),
    ('978-604-2-24747-4', 2, 'Kim', 'Duẩn', 'Author'),
    ('978-604-2-37886-4', 1, 'Lê', 'Văn Nghĩa', 'Author'),
    ('978-604-2-42572-8', 1, 'Trần', 'Đức Tiến', 'Author'),
    ('978-604-2-31254-7', 1, 'Ernest', 'Hemingway', 'Author'),
    ('978-604-2-24743-6', 1, 'Hector', 'Malot', 'Author'),
    ('978-604-2-24745-0', 1, 'Jules', 'Verne', 'Author'),
    ('978-604-2-35413-4', 1, 'Antoine', 'de Saint Exupéry', 'Author'),
    ('978-604-2-28221-5', 1, 'Nikolai', 'A. Ostrovsky', 'Author'),
    ('978-604-2-35422-6', 1, 'Harriet', 'Beecher Stowe', 'Author'),
    ('978-604-2-22157-3', 1, 'Lỗ', 'Tấn', 'Author'),
    ('978-604-2-42432-5', 1, 'Jack', 'London', 'Author'),
    ('978-604-2-42432-5', 2, 'Maurizio', 'A.C. Quarello', 'Illustrator'),
    ('978-604-2-01107-5', 1, 'Roald', 'Dahl', 'Author'),
    ('978-604-2-37187-2', 1, 'Roald', 'Dahl', 'Author'),
    ('978-604-2-31196-0', 1, 'Roald', 'Dahl', 'Author'),
    ('978-604-2-37996-0', 1, 'Mitch', 'Albom', 'Author'),
    ('978-604-2-41828-7', 1, 'Frances', 'Hodgson Burnett', 'Author'),
    ('978-604-2-35455-4', 1, 'Mark', 'Twain', 'Author'),
    ('978-604-2-08423-9', 1, 'Luis', 'Prats', 'Author'),
    ('978-604-2-08423-9', 2, 'Zuzanna', 'Celej', 'Author'),
    ('978-604-2-42429-5', 1, 'Alexander', 'Pushkin', 'Author'),
    ('978-604-2-42429-5', 2, 'Hugo', 'Bogo', 'Illustrator'),
    ('978-604-2-41846-1', 1, 'H.', 'P. Lovecraft', 'Author'),
    ('978-604-2-41849-2', 1, 'Tiêu', 'Hồng', 'Author'),
    ('978-604-2-41848-5', 1, 'Lão', 'Xá', 'Author'),
    ('978-604-2-24784-9', 1, 'Trần', 'Trọng Kim', 'Author'),
    ('978-604-2-41823-2', 1, 'Đỗ', 'Đức Hùng', 'Author'),
    ('978-604-2-41823-2', 2, 'Quỳnh', 'Cư', 'Author'),
    ('978-604-2-36257-3', 1, 'Tạ', 'Huy Long', 'Author'),
    ('978-604-2-36257-3', 2, 'Dương', 'Trung Quốc', 'Author'),
    ('978-604-2-36257-3', 3, 'Hiếu', 'Minh', 'Author'),
    ('978-604-2-36257-3', 4, 'Huyền', 'Trang', 'Author'),
    ('978-604-2-03481-4', 1, 'Tạ', 'Huy Long', 'Author'),
    ('978-604-2-03481-4', 2, 'Nguyễn', 'Việt Hà', 'Author'),
    ('978-604-2-23305-7', 1, 'Nguyễn', 'Huy Thắng', 'Author'),
    ('978-604-2-23305-7', 2, 'Lê', 'Minh Hải', 'Author'),
    ('978-604-2-03488-3', 1, 'Minh', 'Hiếu', 'Author'),
    ('978-604-2-03488-3', 2, 'Tạ', 'Huy Long', 'Author'),
    ('978-604-2-26365-8', 1, 'Hồ', 'Chí Minh', 'Author'),
    ('978-604-2-26365-8', 2, 'Lê', 'Minh Hải', 'Author'),
    ('978-604-2-36841-4', 1, 'Catherine', 'D. Hughes', 'Author'),
    ('978-604-2-36835-3', 1, 'Catherine', 'D. Hughes', 'Author'),
    ('978-604-2-36835-3', 2, 'David', 'A. Aguilar', 'Author'),
    ('978-604-2-03328-2', 1, 'Vân', 'Phàm', 'Author'),
    ('978-604-2-03328-2', 2, 'Vũ', 'Khai Liên', 'Author'),
    ('978-604-2-37051-6', 1, 'Bodo', 'Schäfer', 'Author'),
    ('978-604-2-42085-3', 1, 'Ellen', 'Hendriksen', 'Author'),
    ('978-604-2-25065-8', 1, 'Fujiko', 'F Fujio', 'Author'),
    ('978-604-2-25065-8', 2, 'Hiroshi', 'Murata', 'Author'),
    ('978-604-2-25065-8', 3, 'Nichinouken', '', 'Author'),
    ('978-604-2-05497-3', 1, 'Fujiko', 'F Fujio', 'Author'),
    ('978-604-2-39521-2', 1, 'Fujiko', 'F Fujio', 'Author'),
    ('978-604-2-33225-5', 1, 'Eiichiro', 'Oda', 'Author'),
    ('978-604-2-33225-5', 2, 'Yuto', 'Tsukuda', 'Author'),
    ('978-604-2-33225-5', 3, 'Shun', 'Saeki', 'Author'),
    ('978-604-2-26038-1', 1, 'Akira', 'Toriyama', 'Author');

-- Only books that are not in the database yet
DELETE FROM seed_book s USING book b WHERE b.isbn = s.isbn;
DELETE FROM seed_author a WHERE NOT EXISTS (SELECT 1 FROM seed_book s WHERE s.isbn = a.isbn);

INSERT INTO publisher (publisher_name, website, country)
VALUES ('NXB Kim Đồng', 'https://nxbkimdong.com.vn', 'Vietnam')
ON CONFLICT (publisher_name) DO NOTHING;

INSERT INTO category (category_name)
SELECT DISTINCT category FROM seed_book
ON CONFLICT (category_name) DO NOTHING;

INSERT INTO author (first_name, last_name)
SELECT DISTINCT s.first_name, s.last_name FROM seed_author s
WHERE NOT EXISTS (SELECT 1 FROM author a WHERE a.first_name = s.first_name AND a.last_name = s.last_name);

INSERT INTO book (isbn, title, publisher_id, category_id, page_count, format, list_price, weight_grams, cover_image_url)
SELECT s.isbn, s.title, p.publisher_id, c.category_id, s.pages, s.format, s.price, s.weight,
       '/images/covers/' || s.isbn || '.jpg'
FROM seed_book s
JOIN publisher p ON p.publisher_name = 'NXB Kim Đồng'
JOIN category c ON c.category_name = s.category;

INSERT INTO book_author (book_id, author_id, author_order, contribution)
SELECT b.book_id, (SELECT min(a.author_id) FROM author a WHERE a.first_name = s.first_name AND a.last_name = s.last_name),
       s.author_order, s.contribution
FROM seed_author s
JOIN book b ON b.isbn = s.isbn;

INSERT INTO book_inventory (book_id, quantity_on_hand, reorder_level)
SELECT b.book_id, 20, 5 FROM seed_book s JOIN book b ON b.isbn = s.isbn;

COMMIT;
