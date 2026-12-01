<p align="center">
  <img src="docs/images/logo-header.png" alt="Pawfect Supply Co. logo" width="100%">
</p>

<h1 align="center">Pawfect Supply Co.</h1>

<p align="center">
  <b>An integrated inventory and procurement system for a pet supply business.</b><br>
  Product Master · Stock Management · Purchase Management
</p>

<p align="center">
  <img alt="Java 8" src="https://img.shields.io/badge/Java-8-orange">
  <img alt="Swing" src="https://img.shields.io/badge/UI-Java%20Swing-569EA2">
  <img alt="MySQL / MariaDB" src="https://img.shields.io/badge/Database-MySQL%20%2F%20MariaDB-blue">
  <img alt="HikariCP" src="https://img.shields.io/badge/Pool-HikariCP%204.0.3-lightgrey">
  <img alt="NetBeans 8.2" src="https://img.shields.io/badge/IDE-NetBeans%208.2-green">
</p>

---

## About

**Pawfect Supply Co.** is a desktop inventory ERP built as the final project for **ICT 132** (BSCS 4B). It follows a pet supply business from the moment a product is registered, to the moment a supplier delivers it, to the moment it leaves the stockroom, and keeps every stock change traceable.

The system is made of three connected modules, backed by registries and reports:

| Module | What it does |
|---|---|
| **Product Master** | Registers products and categories, with supplier, base price, expiry date and description, and a *View Details* screen for each product. |
| **Purchase Management** | Creates purchase orders for suppliers, places them, records deliveries (full or partial) and tracks each order's status. |
| **Stock Management** | Records stock-out (issuance) and stock adjustments, and keeps the stock ledger in step with every receiving, issuance and adjustment. |

Supporting screens: **Dashboard**, **Supplier Registry**, **Employee Registry** and **Reports**.

## Features

- **Dashboard** with inventory summary, low-stock alerts and recent purchase orders.
- **Product Master** with categories, formatted product IDs (`PRD-001`) and a product details dialog.
- **Supplier Registry** with required contact fields and an Active / Inactive status, so you know who is still available for transactions.
- **Employee Registry** with required contact number and email.
- **Purchase orders** with line items, order total, place order, partial and full delivery, and cancellation.
- **Receiving** that raises stock automatically and rejects over-receiving.
- **Stock-out and adjustments** that cannot take stock below zero and always record who did it and why.
- **Stock ledger** (`stock_movements`): every change in stock is one row, written in the same database transaction as the change itself.
- **Reports** for receiving, issuance and adjustment, filtered by date, supplier, product or employee, with print support.
- **Business rules and validations** shown as plain messages (required fields, quantities above zero, records in use cannot be deleted, and more).

## Architecture

The code follows a strict layered design. Each layer only talks to the one below it.

```
  GUI (Swing forms)          passive views, built in the NetBeans designer
        |
  Screen services            attach listeners and run screen logic
        |
  Business services          validation and business rules
        |
  DAO (interfaces + impl)    all SQL and transactions
        |
  MySQL / MariaDB            schema, views, seed data
```

- The **GUI classes** (`*Panel`, `*Dialog`, `MainFrame`) contain only generated layout code, styling and public components. Their event handlers are empty.
- **Screen services** (`<GuiClass>Service`) are the only classes, together with `FormHelper`, that use Swing for logic.
- **Business services**, **DAOs**, **models** and **utilities** have no Swing or AWT imports.
- Database access uses a **HikariCP** connection pool. Receiving, issuance and adjustment each run in **one transaction**.
- Related tables use foreign keys (one-to-many relationships) with `RESTRICT`, so a record that is in use cannot be deleted.

## Tech stack

| Area | Technology |
|---|---|
| Language | Java 8 |
| UI | Java Swing, designed with the NetBeans 8.2 GUI Builder (`.form` files) |
| Database | MySQL 8 or MariaDB 10.4 (tested with XAMPP) |
| Connection pool | HikariCP 4.0.3 |
| JDBC driver | MySQL Connector/J 8.0.33 |
| Logging | SLF4J 1.7.36 API (plus an optional binding, see below) |
| IDE | Apache NetBeans 8.2 |

## Project structure

```
PawfectSupplyCo/
├── database/
│   ├── schema.sql        tables, constraints, views
│   ├── seed.sql          demo data
│   ├── tests.sql         business-rule tests
│   └── reconcile.sql     checks that stock matches the ledger (should return no rows)
├── docs/
│   └── images/           README images
├── src/
│   ├── db.properties     database connection settings
│   ├── icons/            logo and button icons
│   └── pawfectsupplyco/
│       ├── main.java     application start-up
│       ├── *Panel / *Dialog (.java, .form)    GUI
│       ├── service/      screen services and business services
│       ├── dao/          DAO interfaces, BaseDao, DbConfig
│       │   └── impl/     DAO implementations (SQL)
│       ├── model/        plain data classes
│       └── util/         exceptions and formatting helpers
└── README.md
```

## Getting started

### Requirements

- JDK 8
- Apache NetBeans 8.2
- XAMPP (or any MySQL 8 / MariaDB 10.4 server)
- Libraries added to the NetBeans project:
  - `HikariCP-4.0.3.jar`
  - `mysql-connector-j-8.0.33.jar`
  - `slf4j-api-1.7.36.jar`

### 1. Create the database

Start **MySQL** in the XAMPP Control Panel, open the **XAMPP Shell**, go to the project folder and run the scripts in this order:

```bash
mysql -u root < database\schema.sql
mysql -u root < database\seed.sql
```

If your MySQL user has a password, add `-p`. Running `schema.sql` recreates the database, so use it whenever you want a clean start with the demo data.

To check the data afterwards:

```bash
mysql -u root < database\tests.sql
mysql -u root < database\reconcile.sql
```

`reconcile.sql` should return no rows.

### 2. Configure the connection

Open `src/db.properties` and set your database user and password. The default database name is `pawfect_supply_db` on `localhost:3306`.

> **Do not commit your real password.** Keep the committed copy generic (for example `username=root` and an empty password) and change it only on your own machine.

### 3. Run the application

1. Open the project in NetBeans 8.2 (**File → Open Project**).
2. Make sure the three libraries above are in the project's **Libraries**.
3. **Clean and Build** (Shift+F11), then **Run** (F6). The main class is `pawfectsupplyco.main`.

### About the SLF4J warning

If the console prints `Failed to load class "org.slf4j.impl.StaticLoggerBinder"`, it is harmless. It only means no logging binding is installed. To silence it, add `slf4j-nop-1.7.36.jar` (silent) or `slf4j-simple-1.7.36.jar` (prints connection pool logs) to the project libraries. Use the same version as `slf4j-api`.

## Database overview

- **Formatted code IDs** as primary keys: `CAT-001`, `PRD-001`, `SUP-001`, `EMP-001`, `PO-2026-0001`, `GR-...`, `SO-...`, `ADJ-...`, generated through an `id_sequences` table.
- **Views** for inventory status, purchase order summary and the reports.
- **Stock ledger**: `stock_movements` records every increase and decrease with its source document.
- **Referential integrity**: `RESTRICT` foreign keys; the application turns a blocked delete into a clear message.

## Roles

Employees are registered with one of four roles: **Admin**, **Manager**, **Clerk** and **Stockroom Staff**.

## Team

ICT 132 Final Project, BSCS 4B

- Kia I. Soguilon
- Kaye Emperado
- AJ Dionio
- Jito Aguadera
- Eryth Gange

## Notes

This project was made for academic purposes. All names, suppliers and products in the demo data are fictional.
