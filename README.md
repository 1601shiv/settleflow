# SettleFlow — Group Expense & Debt Simplifier

SettleFlow is a full-stack group expense and debt-simplification web application. Instead of tracking isolated bills, its core **greedy two-heap graph optimization engine** takes a tangled web of group IOUs (for example, overlapping trip expenses) and collapses them into the minimum number of settlement transfers, complete with **shareable NPCI UPI payment links**.

---

## Key Features

- **Before vs. After Debt Simplification:** Compares raw pairwise IOUs against the minimized settlement transfers with percentage reduction metrics.
- **Shareable UPI Payment Links:** Generates ready-to-pay `upi://pay?pa=...&pn=...&am=...&cu=INR` deep links and one-click link copying for each transfer.
- **Flexible Expense Splitting (`@Transactional`):** Supports **Equal Splits** (with deterministic penny/paise remainder distribution), **Custom Splits** (exact-sum validation), **Edit & Delete Expense**, and **Remove Member from Expense** (automatic proportional re-splitting).
- **One-Click Settlements:** Records settlements directly in the ledger so member balances zero out without extra join tables.
- **Stateless JWT Security & Group Authorization:** BCrypt password hashing, JJWT tokens, and per-group membership checks on every endpoint.

---

## Tech Stack

| Layer | Technology | Role |
|---|---|---|
| **Frontend** | React 19 (Vite), Tailwind CSS v4, React Router, Axios | Editorial dashboard, equal/custom split forms, Before vs. After simplification cards, UPI links |
| **Backend** | Spring Boot 4.2.0, Spring WebMVC, Spring Data JPA, Bean Validation | REST APIs, `@Transactional` split & settlement persistence, global exception handling, `DebtSimplificationService` |
| **Security** | Spring Security 7 + JJWT (`0.12.6`) | Stateless JWT authentication & group-membership authorization |
| **Database** | PostgreSQL 18 / 16 (plus H2 `dev` profile) | 4-entity relational schema with Hibernate ORM |

---

## Database Schema (4 Core Entities)

1. **`User`** (`users`): `id`, `name`, `email`, `passwordHash`, `upiId`
2. **`ExpenseGroup`** (`expense_groups` + `group_members`): `id`, `name`, `createdBy`, `createdAt`, `@ManyToMany Set<User> members`
3. **`Expense`** (`expenses`): `id`, `group`, `paidBy`, `description`, `totalAmount` (`BigDecimal`), `settlement` (`boolean`), `createdAt`
4. **`ExpenseSplit`** (`expense_splits`): `id`, `expense`, `user`, `owedAmount` (`BigDecimal`)

---

## How the Debt-Simplification Algorithm Works

Inside [`DebtSimplificationService`](backend/src/main/java/com/settleflow/service/DebtSimplificationService.java):

1. **Compute Net Balance per Member:**
   $$\text{net}(u) = \sum_{\text{paid by } u} \text{totalAmount} - \sum_{\text{owed by } u} \text{owedAmount}$$
2. **Partition into Two Max-Heaps (`PriorityQueue`):**
   - **Creditors** ($\text{net} > 0$) ordered largest credit first.
   - **Debtors** ($\text{net} < 0$) ordered largest debt first.
3. **Greedy Matching ($O(E + N \log N)$):**
   - Pop the largest creditor $C$ and largest debtor $D$, emit one transfer `D -> C` for $\min(\text{credit}, \text{debt})$ with a generated UPI link, and push any remaining balance back onto its heap.
   - Guarantees at most $N - 1$ transfers for a group of $N$ members.

---

## REST API Endpoints

### Auth
| Method | Endpoint | Description |
|---|---|---|
| `POST` | `/api/auth/register` | Register a user (`name`, `email`, `password`, optional `upiId`) and return JWT |
| `POST` | `/api/auth/login` | Authenticate credentials and return JWT |
| `GET` | `/api/auth/me` | Fetch the current authenticated user's profile |

### Groups, Expenses & Simplification
| Method | Endpoint | Description |
|---|---|---|
| `POST` | `/api/groups` | Create a new expense group |
| `GET` | `/api/groups` | List groups the authenticated user belongs to |
| `GET` | `/api/groups/{groupId}` | Get group details, members, and ledger entries |
| `DELETE` | `/api/groups/{groupId}` | Delete a group along with its expenses and splits |
| `POST` | `/api/groups/{groupId}/members` | Add a registered member by email |
| `POST` | `/api/groups/{groupId}/expenses` | Add an expense (`EQUAL` or `CUSTOM` split inside `@Transactional`) |
| `PUT` | `/api/groups/{groupId}/expenses/{expenseId}` | Edit an existing expense and recompute splits |
| `DELETE` | `/api/groups/{groupId}/expenses/{expenseId}` | Delete an expense or settlement entry |
| `DELETE` | `/api/groups/{groupId}/expenses/{expenseId}/members/{userId}` | Remove a member from an expense and re-split remaining shares |
| `GET` | `/api/groups/{groupId}/simplify` | Run the greedy graph algorithm and return raw IOUs, simplified transfers (`{ fromUser, toUser, amount, upiLink }`), and member balances |
| `POST` | `/api/groups/{groupId}/settle` | Record a settlement payment to zero out a debt |

---

## Running Locally

### 1. Database Setup (PostgreSQL)
Create the `settleflow` database in local PostgreSQL (or start the Docker container):
```sql
CREATE DATABASE settleflow;
```
Or with Docker:
```bash
docker compose up -d
```
Update `username` and `password` in [`backend/src/main/resources/application.yml`](backend/src/main/resources/application.yml) (or pass `DB_USERNAME` and `DB_PASSWORD` environment variables).

### 2. Start the Backend (Port `8080`)
```bash
cd backend
./mvnw.cmd spring-boot:run
```
> **Quick H2 Mode (no PostgreSQL required):** `./mvnw.cmd spring-boot:run "-Dspring-boot.run.profiles=dev"`

On startup, `DataSeeder` automatically creates a sample **Goa Trip** group if `shiv@gmail.com` does not exist yet:
- **Demo login:** `shiv@gmail.com` / `123456`

### 3. Start the Frontend (Port `5173`)
```bash
cd frontend
npm install
npm run dev
```
Open **`http://localhost:5173`** in your browser.

---

## Running Tests
```bash
cd backend
./mvnw.cmd test
```
Includes unit tests for the greedy two-heap engine (`DebtSimplificationServiceTest`) and full end-to-end MockMvc integration tests (`SettleFlowApiTest`).
