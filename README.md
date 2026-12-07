# Restaurant POS

> A desktop point-of-sale application for single-terminal restaurant operations built with Java Swing, FlatLaf, and embedded SQLite.

## Description

**Restaurant POS** helps food service teams run daily counter operations from one desktop computer. Staff can record dine-in and takeout orders, manage menu items and availability, export date-filtered sales reports to CSV, Excel, or PDF, and back up local SQLite data.

### The Story Behind It

This project started in 2023 as a Grade 11 standalone Java Maven project using a classic skeuomorphic Java Swing Look and Feel (Apple Aqua-style). The current version replaces it with a flat modern `FlatLaf` interface and adds security, embedded database migrations, live input validation, reporting, native installers, and automated tests.

---

## Installation & Getting Started

Install Restaurant POS directly on your computer. You do not need to clone the repository or install an external database server. On first launch, the application creates a local SQLite database (`restaurant-pos.db`) automatically.

### Choose an Installation Method

| Method | Operating System | Prerequisites | Install Location | Shortcut Created |
| :--- | :--- | :--- | :--- | :--- |
| **Windows Installer (`.exe`)** | Windows | None (bundles Java runtime) | Standard Windows app folder | Start Menu and Desktop |
| **`install.bat`** | Windows | Java 21 or higher | `%LOCALAPPDATA%\RestaurantPOS` | Desktop shortcut |
| **`install.sh`** | Linux, macOS | Java 21 or higher | `~/.local/share/restaurant-pos` | `~/.local/bin/restaurant-pos` and Linux app menu |
| **Executable JAR (`app.jar`)** | Windows, Linux, macOS | Java 21 or higher | Any folder | None |

### Option 1: Standalone Windows Installer (`.exe`)

Use this option on Windows for a standard setup wizard with no prerequisites.

1. Download `RestaurantPOS-1.0.0.exe` from the [Releases](https://github.com/alxxrzfyr/restaurant-pos/releases) page.
2. Double-click `RestaurantPOS-1.0.0.exe` and follow the setup prompts.
3. Open **Restaurant POS** from the Start Menu or Desktop shortcut.

### Option 2: Automated 1-Click Installer Scripts

Install Java 21 or higher ([Eclipse Temurin](https://adoptium.net/)) first. Run the matching script from the `restaurant-pos/` folder.

#### On Windows

Double-click `install.bat` or run it in Command Prompt:

```cmd
install.bat
```

The script checks your Java version, copies `app.jar` to `%LOCALAPPDATA%\RestaurantPOS`, and creates a **Restaurant POS** Desktop shortcut.

#### On Linux / macOS

Run this command in your terminal:

```bash
./install.sh
```

The script checks your Java version, copies `app.jar` to `~/.local/share/restaurant-pos`, installs the `restaurant-pos` command in `~/.local/bin`, and creates a Linux desktop menu entry.

### Option 3: Run Directly from Executable JAR

With Java 21 or higher installed, run this command from the folder that contains `target/app.jar`:

```bash
java -jar target/app.jar
```

<details>
<summary>Option 4: Build and Run from Source (Developers)</summary>

#### Prerequisites

- Install Java Development Kit (JDK) 21 or higher ([Eclipse Temurin](https://adoptium.net/)).
- Install Apache Maven 3.8 or higher ([Apache Maven](https://maven.apache.org/install.html)).

#### Build Steps

Run these commands from the directory where you want to clone the repository:

```bash
git clone https://github.com/alxxrzfyr/restaurant-pos.git
cd restaurant-pos
mvn clean verify
java -jar target/app.jar
```

#### Default Configuration (`src/main/resources/application.properties`)

```properties
db.file=restaurant-pos.db
db.pool.maxSize=4
db.pool.minIdle=1
db.pool.connectionTimeoutMs=10000
db.busyTimeoutMs=30000

security.login.maxFailedAttempts=5
security.login.lockoutWindowMinutes=15
security.login.lockoutDurationMinutes=15
```

#### Project Structure

```text
restaurant-pos/
├── .github/workflows/
│   └── build-release.yml   # CI verification and Windows jpackage release workflow
├── installer/
│   └── build-package.sh    # Native jpackage build script
├── src/
│   ├── main/java/com/restaurant/pos/
│   │   ├── config/         # AppConfig properties loader
│   │   ├── database/       # HikariCP pool, ConnectionManager, Flyway runner
│   │   ├── exception/      # Domain, validation, auth, and persistence exceptions
│   │   ├── model/          # Order, Payment, User, MenuItem, Category, Money, Cart
│   │   ├── repository/     # Repository interfaces and SQLite JDBC implementations
│   │   ├── security/       # LoginRateLimiter and session helpers
│   │   ├── service/        # Business services, receipts, reports, audit, backups
│   │   ├── ui/             # Swing views, dialogs, theme, and InputFilters
│   │   ├── util/           # ImageStorage, MoneyFormatter, PdfTextSanitizer
│   │   ├── validation/     # Validator and CsvSanitizer
│   │   ├── AppContext.java
│   │   ├── GlobalExceptionHandler.java
│   │   └── Main.java
│   ├── main/resources/     # application.properties, logback.xml, Lucide SVGs, Flyway V1-V7
│   └── test/java/          # JUnit unit, UI filter, and SQLite repository tests
├── install.bat             # Windows installer script
├── install.sh              # Linux and macOS installer script
├── LICENSE                 # MIT License
├── pom.xml                 # Maven build and dependency configuration
└── README.md               # Project documentation
```

</details>

---

## Default Login Credentials

On first launch, the application creates `restaurant-pos.db` in your per-user application data directory, applies all 7 Flyway migrations, seeds sample categories and menu items, and creates one default administrator account:

| Role | Username | Default Password | Access Scope |
| :--- | :--- | :--- | :--- |
| **Administrator** | `admin` | `admin123` | Dashboard, Order history, Menu, Reports, Settings, Staff |

> [!IMPORTANT]
> On your first sign-in with `admin`, the application prompts you to set a new password before you can continue. After you sign in, open **Staff** to create `Cashier` or additional `Administrator` accounts.

---

## Added Features Since Grade 11

The table below compares the original Grade 11 standalone Maven project with the current version:

| Area | Original Grade 11 Version | Current Restaurant POS |
| :--- | :--- | :--- |
| **Security** | Basic login without hashing or audit trail | `BCrypt` (0.10.2) hashing, 15-minute lockout after 5 failed attempts, forced initial password change, admin re-authentication, and SHA-256 hash-chained audit logs |
| **Access Control** | Single user workspace | `Administrator` and `Cashier` roles with cashier-scoped order history and search |
| **Database** | Standalone in-memory or basic local data | Embedded SQLite (`sqlite-jdbc` 3.54.1.0), `HikariCP` (7.1.0) pooling, 7 `Flyway` (13.13.0) migrations (`V1`–`V7`), case-insensitive unique indexes, and local backup/restore |
| **Desktop UI** | Classic skeuomorphic Java Swing Look and Feel (Apple Aqua-style) | `FlatLaf` (3.8), `MigLayout` (11.5.2), `LGoodDatePicker` (11.2.1), embedded Lucide SVG icons, staff profile photos, and menu item photos with fallback placeholders |
| **Input Validation** | Minimal field checks | Centralized `Validator` rules and Swing `InputFilters` blocking invalid text in price, VAT, phone, table, and username fields, rejecting numbers-only or symbols-only names, and checking database prices at checkout |
| **Reports & Receipts** | Plain screen totals | Multi-page PDF receipts and reports (`Apache PDFBox` 3.0.8), Excel workbooks (`Apache POI` 6.0.0), formula-safe CSV exports (`Apache Commons CSV` 1.14.1 + `CsvSanitizer`), and printer selection with business tax fields |
| **Build & Delivery** | Manual Maven run | `SLF4J` + `Logback` logging, Java 21 `-Xlint:all -Werror`, shaded `app.jar`, Windows `jpackage` `.exe`, 1-click `install.bat` / `install.sh`, and 108 `JUnit` (6.1.3) tests |

---

## How It Works

Restaurant POS uses a layered desktop architecture on a single local terminal. Data flows from startup and authentication through Swing input guards, domain services, and SQLite repositories to local storage and exports.

```mermaid
sequenceDiagram
    autonumber
    actor Staff

    box rgba(59, 130, 246, 0.08) App
        participant UI as Swing UI
        participant Svc as Services
    end
    box rgba(245, 158, 11, 0.08) Storage & Output
        participant DB as SQLite & Flyway
        participant Out as Receipts & Exports
    end

    rect rgba(59, 130, 246, 0.06)
        UI->>DB: Run Flyway V1-V7 & seed admin
        Staff->>+UI: Sign in
        UI->>+Svc: Verify BCrypt & rate limit
        Svc->>DB: Check user & SHA-256 audit log
        alt Administrator
            Svc-->>UI: Admin workspace (Dashboard, Menu, Reports, Settings, Staff)
        else Cashier
            Svc-->>UI: Cashier terminal (Orders, History, Menu)
        end
        deactivate Svc
        deactivate UI
    end

    rect rgba(16, 185, 129, 0.06)
        loop Build order
            Staff->>UI: Add items & table info (InputFilters + live VAT)
        end
        Staff->>+UI: Pay (Cash / Card)
        UI->>+Svc: Validate, check live prices & process payment
        Svc->>DB: Commit order, payment & audit chain
        Svc-->>-UI: Completed order
        opt Receipt output
            UI->>Out: Print or export PDF (PDFBox)
        end
        deactivate UI
    end

    rect rgba(245, 158, 11, 0.06)
        Note over Staff,Out: Admin Operations
        Staff->>UI: Filter reports, void order (re-auth), or backup/restore .db
        UI->>Svc: Execute via Report, Order, or BackupService
        Svc->>DB: Query / update SQLite & audit log
        opt Export report
            UI->>Out: Save CSV (CsvSanitizer), Excel (POI), or PDF
        end
    end
```

1. **Startup and migration:** `Main` loads `application.properties`, installs `FlatLaf`, opens the `HikariCP` pool, runs `Flyway` migrations (`V1`–`V7`), initializes `ImageStorage`, and seeds the default `admin` account if no users exist.
2. **Sign-in and access control:** `AuthService` enforces `LoginRateLimiter` and verifies the `BCrypt` hash. First-time `admin` sign-ins force a password change before opening `AdminMainFrame` or `CashierMainFrame`.
3. **Input guards and domain validation:** Forms attach `InputFilters` to block invalid characters on typing and paste. Domain services enforce `Validator` rules, verify database prices and availability at checkout, and scope cashier data to the signed-in cashier.
4. **Persistence and audit trail:** Services write through `Repository` interfaces into `Sqlite*Repository` implementations over `ConnectionManager`. Security and operational events write SHA-256 hash-chained records through `AuditService`.
5. **Receipts, exports, and backups:** `ReceiptFormatter` prints to the selected printer or writes PDF receipts with `PDFBox`. Reports export to formula-safe CSV (`CsvSanitizer`), Excel (`.xlsx`), and PDF, while `BackupService` saves and restores `.db` snapshots and re-runs migrations.

---

## Features

### Role Capabilities

| Capability | Administrator | Cashier |
| :--- | :---: | :---: |
| Take dine-in and takeout orders | — | Yes |
| Capture Cash, Debit Card, and Credit Card payments | — | Yes |
| View and reprint receipts | All orders | Own orders only |
| Void paid orders with reason and password check | Yes | — |
| View executive dashboard and sales charts | Yes | — |
| Export sales reports (CSV, Excel, PDF) | Yes | — |
| Manage categories, menu items, prices, and photos | Yes | Browse only |
| Manage staff accounts, roles, and password resets | Yes | — |
| Configure business tax details, VAT, printer, and backups | Yes | — |

### Feature Summary

- **Executive Dashboard:** View today's gross sales, net revenue, completed order count, and average order value. Inspect daily, weekly, and monthly charts, top-selling items, and recent orders.
- **POS Ordering Terminal:** Browse categorized menu items with photos and select `Dine-in` or `Takeout`. Enter optional table numbers and notes while the application calculates subtotal and VAT live.
- **Payments & Receipts:** Accept `Cash`, `Debit Card`, or `Credit Card` payments, print receipts on the selected printer, or export receipts to PDF. Card payments use a local payment simulator (`MockPaymentProcessor`).
- **Menu & Catalog Management:** Create and edit categories and menu items. Set selling prices, optional unit costs, photos, and availability states.
- **Reports & Analytics:** Filter sales by custom date range or presets (`Today`, `This week`, `This month`). Export results to CSV, Excel (`.xlsx`), or PDF.
- **Printing, Settings & Backups:** Set restaurant name, branch, address, phone, TIN, VAT registration, BIR permit numbers, VAT rate, and receipt printer. Create and restore local SQLite backups.

---

## Usage Guide

Follow this checklist during first-day store setup:

- [ ] **Sign in:** Start the application, sign in as `admin`, and set a new password when prompted.
- [ ] **Configure business details:** Open **Settings** to enter your restaurant name, tax details, VAT rate, and receipt printer.
- [ ] **Set up the menu:** Open **Menu** to add categories and menu items with selling prices, optional unit costs, photos, and availability states.
- [ ] **Create staff accounts:** Open **Staff** to add `Cashier` accounts for daily order entry.
- [ ] **Run a test order:** Sign in as a cashier, open **New order**, add items, choose `Dine-in` or `Takeout`, click **Pay**, and test receipt printing or PDF export.
- [ ] **Save a baseline backup:** Sign in as an administrator, open **Settings**, and click **Create backup** to save a local `.db` copy.

> [!TIP]
> Create a database backup from **Settings** before bulk menu changes or version upgrades. You can restore any saved `.db` file from the same panel.

<details>
<summary>Keyboard Shortcuts & Live Input Guards</summary>

#### Keyboard Shortcuts

| Shortcut | Screen | Action |
| :--- | :--- | :--- |
| <kbd>F1</kbd> | Administrator / Cashier | Open **Dashboard** (Admin) or **New order** (Cashier) |
| <kbd>F2</kbd> or <kbd>Ctrl</kbd>+<kbd>N</kbd> | Cashier | Open **New order** |
| <kbd>F3</kbd> or <kbd>Ctrl</kbd>+<kbd>F</kbd> | Administrator / Cashier | Open **Search** (orders and menu items) |
| <kbd>0</kbd>–<kbd>9</kbd> or <kbd>Numpad 0</kbd>–<kbd>9</kbd> | Payment dialog | Enter cash amount tendered |
| <kbd>Backspace</kbd> / <kbd>Delete</kbd> | Payment dialog | Delete last digit / clear tendered amount |
| <kbd>Enter</kbd> | Active dialog | Submit the primary action |
| <kbd>Esc</kbd> | Active dialog | Close the dialog without saving |

#### Live Input Guards

- **Price and cost fields:** Accept digits and at most one decimal point with up to 2 decimal places (`0.01` to `9,999,999.99` for selling prices). The filter blocks letters, symbols, and negative signs.
- **VAT rate field:** Accepts `0.00` to `100.00` with at most 2 decimal places.
- **Item, category, staff, and restaurant names:** Require at least one letter (max 100 characters) and reject numbers-only or symbols-only text.
- **Order quantities:** Accept up to `999` units per menu item line.

</details>

---

## Tech Stack

| Category | Technology | Version |
| :--- | :--- | :--- |
| **Language** | Java (JDK) | 21+ |
| **GUI Framework** | Java Swing, FlatLaf, MigLayout, LGoodDatePicker | 3.8 / 11.5.2 / 11.2.1 |
| **Icons** | Embedded Lucide SVG icons (`flatlaf-extras`) | 3.8 |
| **Persistence** | Embedded SQLite (`sqlite-jdbc`), Flyway, HikariCP | 3.54.1.0 / 13.13.0 / 7.1.0 |
| **Security** | `at.favre.lib:bcrypt` | 0.10.2 |
| **Exports** | Apache PDFBox, Apache POI (`poi-ooxml`), Apache Commons CSV | 3.0.8 / 6.0.0 / 1.14.1 |
| **Logging** | SLF4J, Logback | 2.0.20 / 1.6.8 |
| **Build & Testing** | Apache Maven, `maven-shade-plugin`, `jpackage`, JUnit Jupiter | 3.6.2 / 6.1.3 |

---

## Troubleshooting & FAQ

| Issue | Likely Cause | Solution |
| :--- | :--- | :--- |
| **`UnsupportedClassVersionError`** | The system uses a Java version older than 21. | Install JDK 21 or higher and update `JAVA_HOME` and `PATH`, or use the Windows `.exe` installer. |
| **`mvn: command not found`** | The system cannot find Apache Maven in `PATH`. | Use a prebuilt release installer, or install Maven if you build from source. |
| **Database locked error** | Another Restaurant POS process holds the database lock. | Close the running instance before you start the application again. |
| **Receipt printer not detected** | The OS printer driver is offline or missing. | Connect the printer, install or start the OS driver, and re-open **Settings**. |
| **Corrupted database** | A power loss or crash interrupted a write. | Open **Settings** and select **Restore from backup** to load a `.db` backup. |

---

## Acknowledgments

Thank you to the open-source maintainers and communities whose tools make Restaurant POS possible:

- **User interface & icons:** [FlatLaf](https://www.formdev.com/flatlaf/) (`flatlaf-extras`), [MigLayout](https://www.miglayout.com/), [LGoodDatePicker](https://github.com/LGoodDatePicker/LGoodDatePicker), and [Lucide](https://lucide.dev/) for modern Swing theming, responsive layouts, date pickers, and crisp SVG icons.
- **Database & migrations:** [Xerial SQLite JDBC](https://github.com/xerial/sqlite-jdbc), [Flyway](https://flywaydb.org/), and [HikariCP](https://github.com/brettwooldridge/HikariCP) for embedded local storage, versioned SQL migrations, and fast connection pooling.
- **Security:** [favre-bcrypt](https://github.com/patrickfav/bcrypt) (`at.favre.lib:bcrypt`) for reliable BCrypt password hashing and verification.
- **Receipt & report exports:** [Apache PDFBox](https://pdfbox.apache.org/), [Apache POI](https://poi.apache.org/), and [Apache Commons CSV](https://commons.apache.org/proper/commons-csv/) for multi-page PDF documents, Excel workbooks, and structured CSV exports.
- **Logging, testing & packaging:** [SLF4J](https://www.slf4j.org/), [Logback](https://logback.qos.ch/), [JUnit](https://junit.org/), [Apache Maven](https://maven.apache.org/), and OpenJDK `jpackage` for application logging, automated tests, shaded builds, and standalone native installers.

---

## License

This project uses the [MIT License](LICENSE). Copyright (c) 2023-2026 Alex L. Berin.
