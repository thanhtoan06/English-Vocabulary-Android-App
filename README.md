<div align="center">

# English Vocabulary — Android App

**A native Android application for learning and practicing English vocabulary.**

*Ứng dụng Android hỗ trợ học và luyện tập từ vựng tiếng Anh.*

Vocabulary learning · Interactive practice · Vocabulary tests · Learning progress

[English](#english) · [Tiếng Việt](#tiếng-việt)

</div>

---

# English

## 1. Overview

English Vocabulary is designed to support vocabulary learning through more than flashcards. Learners can study words by topic, build their own collections, practice with different question formats, review difficult words, and track daily learning goals.

The application also includes an administration area for managing the shared vocabulary catalogue and learner accounts.

## 2. Features

### Vocabulary Learning
- Browse a shared vocabulary catalogue organized by topics.
- View word meanings, IPA pronunciation, parts of speech, and English–Vietnamese example sentences.
- Study with interactive flashcards, shuffle cards, and review missed words.
- Save favorite words and access words scheduled for review.
- Search and select vocabulary from topics or personal collections.

### Practice & Vocabulary Tests

The app provides five practice formats:

| Mode | Description |
|---|---|
| English → Vietnamese | Choose the correct Vietnamese meaning for an English word. |
| Vietnamese → English | Choose the correct English word for a Vietnamese meaning. |
| Fill in the Word | Type the English word that matches the given meaning. |
| Word–Meaning Matching | Match English words with their Vietnamese meanings. |
| Listening | Listen to the pronunciation and select the matching answer. |

Vocabulary tests can be configured with a question source, question count, time limit, passing threshold, and question formats. Learners can review previous attempts, inspect answer results, and resume saved unfinished tests.

### Personal Vocabulary Management
- Create and organize personal vocabulary decks.
- Add, edit, and select words for study or practice.
- Import and export vocabulary using CSV files.
- Track learning status and revisit difficult or due words.

### Learning Progress & Reminders
- Set a daily study-time goal.
- Track study duration, daily activity, and learning streaks.
- View learning progress and review history.
- Schedule daily study reminders.
- Add a Word of the Day widget to the Android home screen.

### Administration
- Manage the shared vocabulary topics and word entries.
- Import and export the shared vocabulary catalogue using CSV.
- View learner accounts and lock or unlock access.
- View application and learning activity statistics.

## 3. Technical Highlights

- **Native Android development:** Java-based application using XML layouts and Android View Binding.
- **Firebase integration:** Firebase Authentication for account registration, sign-in, and password reset; Cloud Firestore for user profiles, vocabulary data, and learning records.
- **Vocabulary catalogue management:** A dedicated catalogue repository handles topic and word data, revision tracking, and transaction-based updates.
- **Speech support:** Android TextToSpeech is used for English word pronunciation, including normal and slower playback rates.
- **Background tasks:** WorkManager supports scheduled learning-reminder work.
- **Home-screen integration:** An Android App Widget displays the Word of the Day and selected learning statistics.
- **Role-aware interface:** Separate learner and administrator areas are provided in the application.

## 4. Architecture

The codebase is organized by responsibility and application feature:

```text
EnglishVocabularyApp/
├── app/
│   └── src/main/
│       ├── assets/
│       │   └── sample_topics.csv
│       ├── java/com/example/englishvocabularyapp/
│       │   ├── catalog/       # Vocabulary catalogue, parsing, and repository
│       │   ├── domain/        # Domain rules, including exam policies
│       │   ├── models/        # Application data models
│       │   ├── ui/
│       │   │   ├── admin/     # Administrator screens and tools
│       │   │   ├── analytics/ # Learning activity analytics
│       │   │   ├── auth/      # Registration, sign-in, and password reset
│       │   │   ├── components/ # Reusable UI components
│       │   │   └── user/      # Learner, study, practice, and exam features
│       │   └── utils/         # Firebase, constants, speech, and utilities
│       └── res/               # Layouts, drawables, values, and widget resources
├── gradle/
├── build.gradle.kts
├── settings.gradle.kts
└── gradlew
```

The bundled `sample_topics.csv` contains an initial sample catalogue of 100 words across 10 topics. When the shared Firestore catalogue is empty, the application can use this file to initialize it through the administrator catalogue workflow.

## 5. Tech Stack

| Area | Technologies |
|---|---|
| Language | Java (source and target compatibility: 11) |
| Android | Android SDK, XML layouts, View Binding |
| Build | Gradle 9.6.0, Android Gradle Plugin 9.5.3, JDK toolchain 25 |
| UI | AndroidX AppCompat, AndroidX Activity, ConstraintLayout, Material Components |
| Backend & Data | Firebase Authentication, Cloud Firestore |
| Background Work | AndroidX WorkManager |
| Speech | Android TextToSpeech |
| Platform Integration | Android Notifications, App Widgets |

**Android configuration:** `minSdk 24`, `targetSdk 37`, `compileSdk 37`.


# Tiếng Việt

## 1. Giới thiệu

English Vocabulary là ứng dụng Android native hỗ trợ người học phát triển vốn từ vựng tiếng Anh thông qua nhiều hình thức, không chỉ giới hạn ở flashcard. Người học có thể học từ theo chủ đề, xây dựng bộ từ vựng cá nhân, luyện tập với nhiều dạng câu hỏi, ôn lại những từ còn khó và theo dõi mục tiêu học tập hằng ngày.

Ứng dụng cũng có khu vực quản trị để quản lý kho từ vựng dùng chung và tài khoản người học.

## 2. Chức năng

### Học từ vựng
- Duyệt kho từ vựng dùng chung được tổ chức theo chủ đề.
- Xem nghĩa, phiên âm IPA, từ loại và câu ví dụ Anh–Việt.
- Học bằng flashcard tương tác, xáo trộn thẻ và ôn lại những từ trả lời chưa đúng.
- Lưu từ yêu thích và truy cập danh sách từ cần ôn tập.
- Tìm kiếm và chọn từ vựng từ các chủ đề hoặc bộ từ cá nhân.

### Luyện tập và kiểm tra từ vựng

Ứng dụng cung cấp năm hình thức luyện tập:

| Chế độ | Mô tả |
|---|---|
| English → Vietnamese | Chọn nghĩa tiếng Việt phù hợp với từ tiếng Anh. |
| Vietnamese → English | Chọn từ tiếng Anh phù hợp với nghĩa tiếng Việt. |
| Fill in the Word | Nhập từ tiếng Anh tương ứng với nghĩa được cung cấp. |
| Word–Meaning Matching | Ghép từ tiếng Anh với nghĩa tiếng Việt tương ứng. |
| Listening | Nghe phát âm và chọn đáp án phù hợp. |

Bài kiểm tra từ vựng có thể được cấu hình theo nguồn câu hỏi, số lượng câu hỏi, thời gian làm bài, ngưỡng đạt và dạng câu hỏi. Người học có thể xem lại các lần làm trước, kiểm tra kết quả từng câu và tiếp tục những bài kiểm tra chưa hoàn thành đã được lưu.

### Quản lý bộ từ vựng cá nhân
- Tạo và sắp xếp các bộ từ vựng cá nhân.
- Thêm, chỉnh sửa và chọn từ để học hoặc luyện tập.
- Import và export từ vựng bằng tệp CSV.
- Theo dõi trạng thái học và ôn lại những từ khó hoặc đến hạn ôn tập.

### Tiến độ học tập và nhắc nhở
- Thiết lập mục tiêu thời gian học mỗi ngày.
- Theo dõi thời lượng học, hoạt động hằng ngày và chuỗi ngày học liên tiếp.
- Xem tiến độ học tập và lịch sử ôn tập.
- Lên lịch nhắc học hằng ngày.
- Thêm widget Word of the Day vào màn hình chính Android.

### Quản trị
- Quản lý các chủ đề và từ vựng trong kho dữ liệu dùng chung.
- Import và export kho từ vựng dùng chung bằng CSV.
- Xem tài khoản người học và khóa hoặc mở khóa quyền truy cập.
- Xem thống kê hoạt động của ứng dụng và quá trình học tập.

## 3. Điểm nổi bật về kỹ thuật

- **Phát triển Android native:** Ứng dụng sử dụng Java, XML layout và Android View Binding.
- **Tích hợp Firebase:** Firebase Authentication phục vụ đăng ký, đăng nhập và đặt lại mật khẩu; Cloud Firestore lưu hồ sơ người dùng, dữ liệu từ vựng và lịch sử học tập.
- **Quản lý kho từ vựng:** Repository chuyên biệt xử lý dữ liệu chủ đề và từ vựng, theo dõi phiên bản dữ liệu và cập nhật bằng transaction.
- **Hỗ trợ phát âm:** Android TextToSpeech phát âm từ tiếng Anh, có hỗ trợ tốc độ bình thường và chậm hơn.
- **Tác vụ nền:** WorkManager hỗ trợ lập lịch nhắc học.
- **Tích hợp màn hình chính:** Android App Widget hiển thị Word of the Day và một số thống kê học tập được chọn.
- **Giao diện theo vai trò:** Ứng dụng có khu vực riêng cho người học và quản trị viên.

## 4. Kiến trúc

Mã nguồn được tổ chức theo trách nhiệm và từng nhóm tính năng:

```text
EnglishVocabularyApp/
├── app/
│   └── src/main/
│       ├── assets/
│       │   └── sample_topics.csv
│       ├── java/com/example/englishvocabularyapp/
│       │   ├── catalog/       # Kho từ vựng, phân tích dữ liệu và repository
│       │   ├── domain/        # Quy tắc nghiệp vụ, bao gồm chính sách bài thi
│       │   ├── models/        # Các mô hình dữ liệu của ứng dụng
│       │   ├── ui/
│       │   │   ├── admin/     # Màn hình và công cụ quản trị
│       │   │   ├── analytics/ # Phân tích hoạt động học tập
│       │   │   ├── auth/      # Đăng ký, đăng nhập và đặt lại mật khẩu
│       │   │   ├── components/ # Thành phần giao diện có thể tái sử dụng
│       │   │   └── user/      # Tính năng học, luyện tập và kiểm tra
│       │   └── utils/         # Firebase, hằng số, phát âm và tiện ích
│       └── res/               # Layout, drawable, values và tài nguyên widget
├── gradle/
├── build.gradle.kts
├── settings.gradle.kts
└── gradlew
```

Tệp `sample_topics.csv` đi kèm chứa dữ liệu mẫu gồm 100 từ thuộc 10 chủ đề. Khi kho dữ liệu dùng chung trên Firestore chưa có dữ liệu, ứng dụng có thể sử dụng tệp này để khởi tạo thông qua quy trình quản lý kho từ vựng của quản trị viên.

## 5. Công nghệ sử dụng

| Nhóm | Công nghệ |
|---|---|
| Ngôn ngữ | Java (source và target compatibility: 11) |
| Android | Android SDK, XML layouts, View Binding |
| Build | Gradle 9.6.0, Android Gradle Plugin 9.5.3, JDK toolchain 25 |
| Giao diện | AndroidX AppCompat, AndroidX Activity, ConstraintLayout, Material Components |
| Backend và dữ liệu | Firebase Authentication, Cloud Firestore |
| Tác vụ nền | AndroidX WorkManager |
| Phát âm | Android TextToSpeech |
| Tích hợp nền tảng | Android Notifications, App Widgets |

**Cấu hình Android:** `minSdk 24`, `targetSdk 37`, `compileSdk 37`.
