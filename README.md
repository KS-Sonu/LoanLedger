# 💸 LoanLedger - Managing Informal Loans with Professional Trust

**LoanLedger** is a modern Android application designed to professionalize informal lending between individuals. Whether you're a small-scale lender or a borrower, LoanLedger brings transparency, structure, and accountability to every transaction.

---

## 🚩 The Problem
Informal lending (between friends, family, or local communities) is often managed through messy notebooks, fragmented WhatsApp messages, or memory. This leads to:
*   **Lack of Trust**: Disputes over amounts, interest, or payment dates.
*   **Missing Audit Trails**: No professional record of who paid what and when.
*   **High Default Risk**: Borrowers lack reminders, and lenders lack overview.
*   **Complex Interest Calcs**: Manual math for simple or compound interest is prone to errors.

## ✅ The Solution
LoanLedger provides a high-integrity platform where every loan is a formal digital contract. 
*   **Mutual Accountability**: Both parties must confirm payments before they are finalized.
*   **Admin Arbitration**: A dedicated "Dispute Center" for fair resolution by a neutral third party.
*   **Automated Logic**: Real-time interest calculation and repayment scheduling.
*   **Platform Transparency**: Clean dashboards for everyone involved.

---

## 🚀 Features by Role

### 🏦 For Lenders
*   **Dynamic Loan Creation**: Create loans with Simple or Compound interest.
*   **Payment Tracking**: Record partial or full payments with proof (UPI IDs/Reference numbers).
*   **Smart Dashboard**: Real-time overview of "Total Lent", "Recovered", and "Pending" amounts.
*   **Receipt Generation**: Generate professional PDF receipts for confirmed payments.

### 👤 For Borrowers
*   **Debt Oversight**: View total outstanding debt across multiple lenders.
*   **Repayment Schedule**: Clear month-by-month breakdown of what's due.
*   **Dispute System**: Raise disputes if a lender records an incorrect payment.
*   **Automatic Reminders**: Get notified of upcoming and overdue payments.

### 🛡️ For Administrators
*   **Platform Analytics**: Visual charts (Canvas-based) for volume, growth, and health.
*   **User Management**: Ability to suspend fraudulent accounts or activate new ones.
*   **Dispute Center**: Act as a judge to resolve disagreements between lenders and borrowers.
*   **Audit Logs**: Complete visibility into every loan and transaction on the platform.

---

## 🛠️ Tech Stack
Built with the latest Android development standards:
*   **UI**: Jetpack Compose (Modern, Declarative UI)
*   **Database**: Room Persistence (Offline-first architecture)
*   **Backend**: Firebase (Auth, Firestore, Cloud Messaging)
*   **Architecture**: MVVM (Model-View-ViewModel) + Repository Pattern
*   **Visuals**: Custom Canvas API for data charts and analytics.
*   **Security**: Role-based access control and specific Admin route protection.

---

## 📖 How to Use

### 1. Registration
*   Register as a **Borrower** or **Lender**.
*   *Note: Admin accounts cannot be self-registered for security.*

### 2. Setting Up a Loan (Lender)
*   Tap **Create New Loan**.
*   Enter the Borrower's 10-digit registered phone number.
*   Set your terms (Principal, ROI, Duration).
*   The app automatically generates an EMI schedule.

### 3. Making Payments
*   The Lender records a payment mode (Cash, UPI, etc.).
*   The Borrower receives a notification and must **Confirm** or **Dispute** the record.
*   Once both confirm, the loan balance updates and a PDF receipt is available.

### 4. Resolution
*   If a borrower disputes, the loan enters a "Disputed" state.
*   The Admin reviews the evidence in the **Dispute Center** and rules in favor of either party.

---

## 🛠 Setup & Installation
1.  Clone this repository.
2.  Add your `google-services.json` from Firebase Console to the `app/` directory.
3.  Ensure you have **Kotlin 2.0+** and **Android Studio Ladybug** (or newer).
4.  Build and Run!

---

**Developed by KS Sonu**  
*Building trust in every transaction.* 🤝
