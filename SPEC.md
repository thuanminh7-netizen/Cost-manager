# TECHNICAL SPECIFICATION: PERSONAL EXPENSE MANAGER (ANDROID - GOOGLE PLAY READY)

## 1. PROJECT OVERVIEW & GOALS
- **App Concept:** Ứng dụng quản lý chi tiêu cá nhân tối giản, hướng tới số đông người dùng phổ thông trên Google Play.
- **Core Pillars:**
  1. **Zero Friction:** Mở app lần đầu dùng ngay dưới 15 giây, không bắt buộc đăng nhập.
  2. **Under-3-Second Entry:** Nhập giao dịch siêu tốc qua 1 dòng văn bản tự nhiên (Quick-Add), nút mẫu 1 chạm (Presets), giọng nói (Android SpeechRecognizer) hoặc bàn phím tích hợp máy tính.
  3. **Offline-First & 120Hz Smooth:** 100% hoạt động offline, ghi nhận tức thì vào Room DB; chỉ đồng bộ Google Drive ngầm khi người dùng bật.
  4. **Actionable Insights (100% On-Device):** Tự động đánh giá tốc độ tiêu tiền, cảnh báo bất thường, phát hiện rò rỉ tiền lẻ và chấm điểm sức khỏe tài chính mà không cần server hay trả phí API.
  5. **Google Play Compliant:** Tuyệt đối không dùng quyền nhạy cảm/hạn chế (KHÔNG dùng `NotificationListenerService` ở v1.0, KHÔNG dùng scope `drive` toàn phần).

---

## 2. TECH STACK & ARCHITECTURE RULES
- **Language:** Kotlin (100%).
- **Min SDK / Target SDK:** `minSdk = 26` (Android 8.0), `targetSdk = 35`, `compileSdk = 35`.
- **UI Framework:** Jetpack Compose + Material 3 (`androidx.compose.material3`).
- **Architecture:** MVVM + Clean Architecture (Strict separation: `ui` -> `domain` -> `data`).
- **Dependency Injection:** Hilt (`dagger.hilt.android`).
- **Local Storage:**
  - Room Database (SQLite) — Single Source of Truth.
  - Jetpack DataStore (Preferences) — App settings (theme, currency, cycle start day, PIN/biometric flag, onboarding status).
- **Async & Concurrency:** Kotlin Coroutines + `StateFlow` / `SharedFlow`.
- **Background Tasks:** Jetpack WorkManager (chỉ dùng cho auto-backup Google Drive 1 lần/ngày và kiểm tra hóa đơn định kỳ; TUYỆT ĐỐI không chạy ForegroundService hay polling vòng lặp gây hao pin).
- **Charts:** Tự vẽ bằng Jetpack Compose `Canvas` (nhẹ, mượt 120Hz, tùy biến tương tác chạm mượt và không lỗi xung đột phiên bản thư viện bên thứ ba).
- **Backup & Export:** Google Credential Manager / Google Sign-In + Google Drive REST API v3 (chỉ dùng scope `drive.appdata` và `drive.file`).
- **Security:** `androidx.biometric:biometric` (khóa vân tay/khuôn mặt) + mã PIN hash bằng SHA-256 + salt lưu trong EncryptedSharedPreferences / Keystore.

### Strict Engineering Constraints (Bắt buộc tuân thủ)
1. **Money Precision:** Mọi giá trị tiền tệ PHẢI lưu bằng kiểu `Long` (đơn vị nhỏ nhất, VD: VNĐ lưu nguyên đồng, USD lưu cents). Tuyệt đối không dùng `Float` hoặc `Double` để lưu trữ hay cộng trừ tiền.
2. **Localization Ready:** 100% chuỗi hiển thị phải nằm trong `res/values/strings.xml` (English - default) và `res/values-vi/strings.xml` (Tiếng Việt). Không hardcode text trong Composable.
3. **120Hz Performance:**
   - Mọi `LazyColumn` bắt buộc khai báo `key = { it.id }` và `contentType`.
   - Tuyệt đối không thực hiện phép tính tổng/lọc phức tạp trong Composable; tính sẵn trong `Domain`/`ViewModel` trên `Dispatchers.Default` rồi phát ra `UiState` bất biến (`@Immutable`).
4. **Package Structure:**
   ```text
   com.app.expense/
   ├── data/
   │   ├── local/ (Room entities, DAOs, AppDatabase, Converters, SeedData)
   │   ├── preferences/ (UserPreferencesRepository)
   │   ├── remote/ (GoogleDriveBackupManager, BackupSerializer)
   │   └── repository/ (Repository implementations)
   ├── domain/
   │   ├── model/ (Pure Kotlin domain models)
   │   ├── repository/ (Repository interfaces)
   │   ├── parser/ (QuickAddParser, KeywordDictionary)
   │   ├── analytics/ (SafeToSpendCalculator, BurnRateAnalyzer, AnomalyDetector, LatteFactorDetector, HealthScoreEngine)
   │   └── usecase/ (CRUD & aggregate use cases)
   ├── ui/
   │   ├── theme/ (Color, Type, Shape, Theme)
   │   ├── components/ (CustomCharts, MoneyText, QuickAddSheet, CalculatorPad, EmptyState)
   │   ├── navigation/ (AppNavGraph, BottomNavBar)
   │   ├── onboarding/
   │   ├── home/
   │   ├── history/
   │   ├── reports/
   │   └── settings/
   ├── worker/ (DriveAutoBackupWorker, RecurringTransactionWorker)
   └── di/ (DatabaseModule, RepositoryModule, AppModule)
   ```

---

## 3. DESIGN SYSTEM (UI/UX SPECIFICATION)
- **Theme:** Hỗ trợ đầy đủ Light Mode & Dark Mode (theo hệ thống hoặc chọn thủ công).
- **Color Palette:**
  - `Primary`: `#0F766E` (Teal đậm — tin cậy, dịu mắt) | Dark variant: `#2DD4BF`
  - `IncomeGreen`: `#16A34A` | Dark: `#4ADE80`
  - `ExpenseRed`: `#E11D48` | Dark: `#FB7185`
  - `WarningAmber`: `#D97706` | Dark: `#FBBF24`
  - `BackgroundLight`: `#F8FAFC` | `SurfaceLight`: `#FFFFFF`
  - `BackgroundDark`: `#0F172A` | `SurfaceDark`: `#1E293B`
- **Typography:**
  - Font family: **Plus Jakarta Sans** (nhúng sẵn font `.ttf` trong `res/font` hỗ trợ đầy đủ dấu tiếng Việt).
  - **Tabular Figures:** Tất cả Composable hiển thị số tiền (`MoneyText`) bắt buộc gắn `fontFeatureSettings = "tnum"` để các hàng số thẳng cột.
- **Shapes & Spacing:**
  - Card corner radius: `16.dp`, Button/Chip corner radius: `12.dp`, BottomSheet top corners: `24.dp`.
  - Standard screen horizontal padding: `16.dp`, card spacing: `12.dp`.
- **Icons:** Chỉ dùng duy nhất bộ **Material Icons Rounded** để đồng bộ thị giác.
- **Tactile Feedback:** Gắn `LocalHapticFeedback.current` khi bấm lưu giao dịch, bấm preset 1 chạm, chuyển tab hoặc xác nhận xóa.

---

## 4. DATABASE SCHEMA (ROOM DATABASE)
Tạo 7 bảng sau trong `AppDatabase`:

### 4.1. `wallets`
| Column | Type | Notes |
|---|---|---|
| id | Long (PK, Auto) | |
| name | String | VD: Tiền mặt, Ngân hàng, Ví điện tử |
| type | String | Enum: CASH, BANK, E_WALLET, CREDIT_CARD, SAVINGS |
| initial_balance | Long | Số dư khởi tạo |
| currency_code | String | Mặc định "VND" (hoặc theo locale) |
| icon_name | String | Tên icon ánh xạ sang Material Rounded |
| color_hex | String | Mã màu hex |
| include_in_total | Boolean | true = tính vào tổng số dư chi tiêu |
| sort_order | Int | Thứ tự hiển thị |
| is_archived | Boolean | Xóa mềm để giữ lịch sử giao dịch |
| created_at | Long | Epoch millis |

Lưu ý: Số dư hiện tại của ví = `initial_balance + SUM(income) - SUM(expense) + SUM(transfer_in) - SUM(transfer_out)` tính bằng câu query SQL tối ưu.

### 4.2. `categories`
| Column | Type | Notes |
|---|---|---|
| id | Long (PK, Auto) | |
| name_key | String | Key cho danh mục mặc định (hỗ trợ dịch đa ngôn ngữ) hoặc tên tùy chỉnh |
| is_custom | Boolean | false = mặc định, true = người dùng tự tạo |
| type | String | Enum: EXPENSE, INCOME |
| bucket | String | Enum: NEED (50%), WANT (30%), SAVING (20%), NONE (cho Income) |
| icon_name | String | |
| color_hex | String | |
| sort_order | Int | |
| is_archived | Boolean | |

**Seed Data (Tự nạp khi cài app lần đầu):**
- **Chi tiêu - NEED:** Ăn uống, Đi chợ/Siêu thị, Di chuyển/Xăng xe, Nhà ở/Thuê nhà, Hóa đơn (Điện/Nước/Net), Sức khỏe/Thuốc, Giáo dục/Con cái.
- **Chi tiêu - WANT:** Cafe/Trà sữa, Ăn ngoài/Tiệc tùng, Mua sắm, Giải trí, Du lịch, Quà tặng/Hiếu hỷ, Khác.
- **Chi tiêu - SAVING:** Gửi tiết kiệm, Đầu tư, Quỹ dự phòng.
- **Thu nhập:** Lương, Thưởng, Thu nhập phụ, Hoàn tiền, Bán đồ, Khác.

### 4.3. `transactions`
Indices bắt buộc: `Index("timestamp")`, `Index("wallet_id")`, `Index("category_id")`, `Index("type")`.

| Column | Type | Notes |
|---|---|---|
| id | Long (PK, Auto) | |
| type | String | Enum: EXPENSE, INCOME, TRANSFER |
| amount | Long | Luôn là số dương > 0 |
| wallet_id | Long (FK) | Ví nguồn (hoặc ví nhận nếu là INCOME) |
| to_wallet_id | Long? (FK) | Chỉ dùng khi type == TRANSFER |
| category_id | Long? (FK) | Null khi type == TRANSFER |
| note | String | Ghi chú ngắn |
| timestamp | Long | Thời điểm giao dịch (Epoch millis) |
| recurring_rule_id | Long? | Liên kết nếu tạo từ hóa đơn định kỳ |
| created_at | Long | |
| updated_at | Long | |

### 4.4. `budgets`
| Column | Type | Notes |
|---|---|---|
| id | Long (PK, Auto) | |
| category_id | Long? | null = Ngân sách tổng của cả kỳ; có ID = Ngân sách riêng danh mục |
| amount_limit | Long | Hạn mức |
| period_key | String | Định dạng "YYYY-MM" theo kỳ lương |
| auto_renew | Boolean | Tự động nhân bản sang kỳ tiếp theo |

### 4.5. `recurring_rules`
| Column | Type | Notes |
|---|---|---|
| id | Long (PK, Auto) | |
| title | String | VD: Tiền điện, Internet, Thuê nhà |
| type | String | EXPENSE / INCOME |
| amount | Long | |
| wallet_id | Long | |
| category_id | Long | |
| frequency | String | DAILY, WEEKLY, MONTHLY, YEARLY |
| day_of_period | Int | Ngày lặp (1..31 với Monthly) |
| next_run_at | Long | Thời điểm kế tiếp |
| auto_create | Boolean | true = tự tạo giao dịch, false = chỉ hiện thẻ nhắc trên Home |
| is_active | Boolean | |

### 4.6. `quick_presets`
| Column | Type | Notes |
|---|---|---|
| id | Long (PK, Auto) | |
| label | String | VD: "Cafe", "Ăn sáng", "Đổ xăng" |
| type | String | EXPENSE / INCOME |
| amount | Long | |
| wallet_id | Long | |
| category_id | Long | |
| sort_order | Int | |

### 4.7. `keyword_learning`
| Column | Type | Notes |
|---|---|---|
| keyword | String (PK) | Từ khóa đã chuẩn hóa (lowercase, trim) |
| category_id | Long | Danh mục người dùng đã chọn |
| hit_count | Int | Số lần xác nhận để tính độ ưu tiên |
| last_used_at | Long | |

---

## 5. CORE ALGORITHMS (100% OFFLINE & UNIT-TESTED)

### 5.1. Quick-Add 1-Line Parser (`QuickAddParser`)
Đầu vào: chuỗi tự do (VD: "cafe 35k", "tiền nhà 3tr5", "ăn sáng 40+15", "lương tháng 12 15tr").
Đầu ra: `ParsedTransaction(amount: Long?, type: TransactionType, suggestedCategoryId: Long?, cleanNote: String, suggestMultiply1000: Boolean)`.

Quy tắc xử lý tuần tự:
- Tách biểu thức cộng/trừ đơn giản: Nếu chứa phép tính (VD `35+15` hoặc `35k+15k`), tính tổng trước.
- Nhận diện số tiền bằng Regex đa chuẩn (không phân biệt hoa thường):
  - Dạng ghép triệu: `(\d+)\s*(?:tr|triệu|m)\s*(\d{1,3})` -> VD: `3tr5` = `3_500_000`, `1tr25` = `1_250_000`, `1tr050` = `1_050_000`.
  - Dạng triệu đơn: `(\d+(?:[.,]\d+)?)\s*(?:tr|triệu|m)\b` -> nhân `1_000_000`.
  - Dạng ghép nghìn: `(\d+)\s*k\s*(\d{1,2})\b` -> VD: `25k5` = `25_500`.
  - Dạng nghìn đơn: `(\d+(?:[.,]\d+)?)\s*k\b` -> nhân `1_000`.
  - Dạng số thuần: `\b\d{1,3}(?:[.,]\d{3})+\b` hoặc `\b\d+\b`.
  - Gợi ý x1000 cho VNĐ: Nếu currency là VND, không có hậu tố `k`/`tr`, và số đọc được nằm trong khoảng `1..999` đi kèm chữ, giữ nguyên số nhưng bật `suggestMultiply1000 = true` để UI hiện chip gợi ý `x1.000` (bấm 1 chạm biến `45` -> `45.000`).
- Nhận diện loại giao dịch: Mặc định `EXPENSE`. Đổi sang `INCOME` nếu chuỗi chứa từ khóa thu nhập (`lương`, `thưởng`, `hoàn tiền`, `bán`, `thu nợ`, `salary`, `bonus`, `refund`).
- Nhận diện danh mục (Hybrid Scoring):
  - Tách phần chữ còn lại (sau khi loại bỏ số tiền) thành `cleanNote` và tập token (cả có dấu và không dấu).
  - Ưu tiên 1: Tra bảng `keyword_learning` (sắp xếp theo `hit_count DESC`). Nếu khớp, chọn ngay danh mục đã học.
  - Ưu tiên 2: Tra từ điển mặc định `KeywordDictionary` (ít nhất 150 từ khóa Việt + Anh phổ biến ánh xạ về các danh mục seed).
  - Cơ chế học: Khi người dùng bấm Lưu và có sửa lại danh mục khác với gợi ý, tự động upsert các từ khóa chính trong `cleanNote` vào bảng `keyword_learning` (tăng `hit_count`).

### 5.2. Billing Cycle, Safe-to-Spend & Burn Rate (`BurnRateAnalyzer`)
Hỗ trợ tùy chỉnh Ngày bắt đầu kỳ chi tiêu (`cycleStartDay`, mặc định = 1, người dùng có thể đổi thành ngày nhận lương VD ngày 5 hoặc 10).

```kotlin
// 1. Safe-to-Spend per Day
val remainingBudget = maxOf(0L, totalMonthlyBudget - totalExpenseInCycle)
val remainingDays = maxOf(1, daysBetween(today, cycleEndDate) + 1)
val safeToSpendPerDay = remainingBudget / remainingDays

// 2. Burn Rate Ratio
val budgetSpentPercent = totalExpenseInCycle.toDouble() / totalMonthlyBudget.toDouble()
val daysElapsedPercent = daysElapsedInCycle.toDouble() / totalDaysInCycle.toDouble()
val burnRatio = if (daysElapsedPercent > 0) budgetSpentPercent / daysElapsedPercent else 0.0

// Status Thresholds:
// burnRatio < 1.15  -> SAFE (Green)
// 1.15 <= burnRatio <= 1.30 -> WARNING (Amber)
// burnRatio > 1.30  -> DANGER (Red) + tìm category có tốc độ chi cao nhất để cảnh báo
```

### 5.3. Anomaly Detection & Latte Factor (`AnomalyDetector`, `LatteFactorDetector`)
- **Rolling Baseline Anomaly:**
  - Tính tổng chi của từng danh mục từ đầu kỳ đến ngày `d` hiện tại (`currentMTD`).
  - Tính trung bình cùng số ngày `d` của 3 kỳ gần nhất (`avg3MonthsMTD`).
  - Chỉ cảnh báo nếu có dữ liệu ít nhất 1 kỳ trước, `avg3MonthsMTD > 0`, và `(currentMTD - avg3MonthsMTD) / avg3MonthsMTD > 0.25` (tăng trên 25%) đồng thời mức tăng tuyệt đối vượt ngưỡng nhỏ nhất (VD: `> 100.000 đ` với VNĐ).
- **Latte Factor (Rò rỉ tiền lẻ):**
  - Quét các giao dịch trong kỳ thuộc danh mục có `bucket == WANT` và `amount <= smallExpenseThreshold` (mặc định `100_000L` cho VNĐ, tùy chỉnh được trong Settings).
  - Nếu số giao dịch `>= 10` lần trong kỳ -> Tạo thẻ cảnh báo hiển thị tổng số lần và tổng số tiền cộng dồn.

### 5.4. Financial Health Score (`HealthScoreEngine`) — Thang 100 điểm
Tính theo từng kỳ:
- **Savings Rate (Tối đa 40 điểm):**
  - `savingsRate = (totalIncome - totalExpense) / totalIncome` (nếu `totalIncome == 0`, trả về trạng thái "Chưa có dữ liệu thu nhập" cho thành phần này).
  - `savingsRate >= 0.20` -> 40đ; `<= 0` -> 0đ; tuyến tính ở giữa: `(savingsRate / 0.20) * 40`.
- **Budget Discipline (Tối đa 35 điểm):**
  - Nếu không đặt ngân sách: cho điểm trung bình 20đ kèm gợi ý tạo ngân sách.
  - Nếu có ngân sách: tính tỷ lệ tuân thủ của từng ngân sách (trong hạn mức = 100%, vượt mức trừ tỷ lệ thuận theo % vượt, sàn = 0%), lấy trung bình nhân 35.
- **50/30/20 Balance (Tối đa 25 điểm):**
  - So sánh tỷ lệ thực tế của 3 nhóm `NEED` / `WANT` / `SAVING` trên tổng thu (hoặc tổng chi nếu chưa có thu) với chuẩn 50 / 30 / 20.
  - Độ lệch càng nhỏ điểm càng gần 25 (`score = max(0, 25 - totalDeviationPercent * 0.5)`).
- **Offline Insight Generator:** Sinh tự động 2–3 câu nhận xét ngắn gọn từ kết quả trên (dùng chuỗi tài nguyên có placeholder trong `strings.xml` cho cả tiếng Việt và tiếng Anh).

---

## 6. SCREENS & USER FLOWS

### 6.1. Onboarding (Chỉ hiện lần đầu, < 15 giây)
- Màn 1: Chọn Tiền tệ (tự gợi ý theo Locale máy) + Chọn ngày bắt đầu kỳ chi tiêu (mặc định ngày 1).
- Màn 2: Nhập số dư ban đầu nhanh cho 2 ví mặc định (Tiền mặt, Ngân hàng) — có nút "Bỏ qua" để vào thẳng màn hình chính.
- Không bắt đăng nhập Google ở đây. Sau khi người dùng tạo đủ 3 giao dịch, hiện 1 banner nhỏ (có thể tắt) mời bật sao lưu Google Drive.

### 6.2. Main Navigation
Thanh điều hướng đáy 4 tab + 1 nút FAB `+` nổi bật ở chính giữa:
- **Tab 1 — Tổng quan (Home):**
  - Header: Tháng/Kỳ hiện tại + nút con mắt ẩn/hiện toàn bộ số tiền (Privacy Mode).
  - Balance Card: Tổng số dư + Tổng Thu / Tổng Chi trong kỳ.
  - Safe-to-Spend Card: Hạn mức an toàn mỗi ngày + trạng thái Burn Rate (nếu đã đặt ngân sách).
  - Upcoming Bills Banner: Chỉ hiện khi có hóa đơn định kỳ sắp đến hạn trong 3 ngày tới (nút bấm 1 chạm "Ghi nhận").
  - Quick Presets Row (Horizontal Scroll): Các nút mẫu 1 chạm (bấm = lưu ngay + hiện Snackbar có nút Hoàn tác / Undo trong 4 giây).
  - Recent Transactions: 5 giao dịch gần nhất + nút "Xem tất cả".
- **Center FAB (`+`) — Quick-Add ModalBottomSheet:**
  - Mở tức thì dạng BottomSheet cao ~85% màn hình.
  - Top toggle: Chi tiêu (mặc định) | Thu nhập | Chuyển ví.
  - Smart Input Bar (1 dòng): Nhập "bún bò 45k" + nút Micro (Android SpeechRecognizer để đọc nhanh). Tự động điền số tiền, chọn sẵn danh mục tương ứng và hiển thị chip gợi ý `x1.000` nếu cần.
  - Category Grid: Lưới icon tròn gọn gàng, sắp xếp theo tần suất sử dụng gần đây.
  - Compact Controls Row: Chọn Ví (mặc định ví gần nhất), Chọn Ngày/Giờ (mặc định Hôm nay), Ghi chú.
  - Built-in Calculator Numpad: Bàn phím số lớn ngay nửa dưới màn hình có sẵn phép tính `+`, `-`, `×`, `÷`, phím `000` (cho VNĐ) và nút LƯU nổi bật.
- **Tab 2 — Sổ giao dịch (History):**
  - Bộ chọn kỳ/tháng dạng mũi tên `< Tháng 12/2026 >`.
  - Thanh tìm kiếm tức thì (theo ghi chú, tên danh mục, số tiền) + Filter Chips (Loại, Ví, Danh mục).
  - Danh sách `LazyColumn` gom nhóm theo từng ngày (StickyHeader hoặc header ngày kèm tổng Thu/Chi trong ngày).
  - Vuốt sang trái trên giao dịch để Xóa (kèm Snackbar Undo) hoặc chạm để mở Sheet chỉnh sửa.
- **Tab 3 — Báo cáo & Đánh giá (Reports):**
  - Bộ chọn kỳ + chuyển đổi nhanh Chi tiêu / Thu nhập.
  - Health Score Card: Điểm /100, thanh phân bổ 50/30/20 và 2–3 dòng nhận xét tự động.
  - Alerts Section: Thẻ cảnh báo Burn Rate, Tăng bất thường >25% và Rò rỉ tiền lẻ (chỉ hiển thị những cảnh báo đang kích hoạt).
  - Donut Chart (Custom Canvas): Tỷ trọng từng danh mục; chạm vào lát cắt hoặc mục danh sách để highlight và mở danh sách giao dịch chi tiết của danh mục đó.
  - 6-Month Comparison Bar Chart (Custom Canvas): So sánh Thu và Chi 6 kỳ gần nhất.
  - Budget Progress List: Thanh tiến độ từng ngân sách đổi màu Xanh (<75%) -> Vàng (75–95%) -> Đỏ (>95%).
- **Tab 4 — Cài đặt & Tiện ích (Settings):**
  - Quản lý Ví (Thêm/Sửa/Lưu trữ/Chuyển tiền giữa ví).
  - Quản lý Danh mục & Nhóm 50/30/20.
  - Quản lý Ngân sách & Hóa đơn định kỳ & Mẫu nhập nhanh (Presets).
  - Sao lưu & Khôi phục Google Drive: Đăng nhập Google, xem thời điểm backup gần nhất, nút "Sao lưu ngay", "Khôi phục từ Drive", công tắc "Tự động sao lưu mỗi đêm khi có Wi-Fi".
  - Xuất / Nhập dữ liệu: Xuất file CSV chuẩn UTF-8 (có BOM để mở không lỗi font trên Excel) lưu vào máy hoặc lên Drive (`drive.file`); Nhập lại file CSV/JSON backup.
  - Cá nhân hóa & Bảo mật: Ngôn ngữ (Tiếng Việt / English), Tiền tệ, Ngày bắt đầu kỳ, Giao diện (Sáng/Tối/Hệ thống), Khóa ứng dụng (Vân tay / Mã PIN), Chính sách bảo mật & Phiên bản app.

---

## 7. GOOGLE DRIVE BACKUP SPECIFICATION
- **OAuth Scopes (Strict):**
  - `https://www.googleapis.com/auth/drive.appdata` -> Lưu file backup tự động/thủ công (`expense_backup_v1.json.gz`).
  - `https://www.googleapis.com/auth/drive.file` -> Chỉ yêu cầu khi người dùng chọn xuất báo cáo CSV trực tiếp lên thư mục Google Drive.
- **Backup Format:** Đóng gói toàn bộ dữ liệu các bảng Room + `schemaVersion` + `exportedAt` + `checksum` (SHA-256) thành JSON nén GZIP.
- **Safe Restore Protocol:**
  - Tải file từ `appDataFolder`, giải nén và kiểm tra `checksum` + `schemaVersion`.
  - Thực hiện ghi đè toàn bộ trong một `@Transaction` duy nhất của Room (`runInTransaction`). Nếu có bất kỳ lỗi nào, tự động rollback giữ nguyên dữ liệu cũ trên máy.
- **Auto-Backup WorkManager:** `PeriodicWorkRequest` chu kỳ 24 giờ với ràng buộc `NetworkType.UNMETERED` (Wi-Fi) và `setRequiresBatteryNotLow(true)`.
- **Build Safety:** Tách cấu hình OAuth Client ID vào `BuildConfig` / `local.properties` kèm fallback thông báo hướng dẫn cấu hình nếu chưa gắn Client ID, đảm bảo project luôn biên dịch thành công (`assembleDebug`) ngay cả trước khi cấu hình Google Cloud Console.

---

## 8. PHASED IMPLEMENTATION PLAN (FOR ANTIGRAVITY)
Thực hiện tuần tự từng giai đoạn. Sau mỗi giai đoạn phải đảm bảo biên dịch thành công (`./gradlew assembleDebug`) và vượt qua Unit Tests trước khi chuyển sang giai đoạn tiếp theo.

- **Phase 1 — Foundation, Theme & Database:**
  - Khởi tạo cấu trúc project Clean Architecture + Hilt + Compose Material 3 + Font Plus Jakarta Sans + Light/Dark Theme + `strings.xml` (EN & VI).
  - Cài đặt đầy đủ 7 bảng Room DB, DAO queries tối ưu, Database Seed Data và DataStore Preferences.
  - Dựng khung Navigation (4 tab + Center FAB) và luồng Onboarding.
- **Phase 2 — Quick-Add Engine, Home & History:**
  - Triển khai `QuickAddParser` + `KeywordDictionary` + cơ chế `keyword_learning`. Bắt buộc viết bộ JUnit tests kiểm tra đầy đủ các trường hợp (`35k`, `3tr5`, `25k5`, `40+15`, `lương 15tr`, tiếng Việt có/không dấu).
  - Xây dựng `QuickAddBottomSheet` (Smart 1-line bar + Voice button + Category grid + Calculator Numpad).
  - Hoàn thiện màn hình Home (Privacy toggle, Presets 1 chạm + Undo, Recent list) và History (Search, Filter chips, Daily grouped LazyColumn, Swipe-to-delete).
- **Phase 3 — Budgets, Recurring & Analytics Engine:**
  - Triển khai `SafeToSpendCalculator`, `BurnRateAnalyzer`, `AnomalyDetector`, `LatteFactorDetector`, `HealthScoreEngine` kèm JUnit tests cho từng module...
