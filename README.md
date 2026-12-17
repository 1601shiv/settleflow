# SettleFlow — Group Expense & Debt Simplifier

SettleFlow is a full-stack group expense manager that takes overlapping group expenses and simplifies them into the minimum number of transactions with shareable UPI payment links.

## Tech Stack

- **Frontend:** React (Vite), React Router, Axios
- **Backend:** Spring Boot 4.2.0, Spring WebMVC, Spring Data JPA, Bean Validation
- **Security:** Spring Security + JWT (`jjwt`)
- **Database:** PostgreSQL (with an optional H2 `dev` profile for quick local testing)

## Database Schema (4 Entities)

1. `User`: `id`, `name`, `email`, `passwordHash`, `upiId`
2. `ExpenseGroup`: `id`, `name`, `createdBy`, `createdAt`, `@ManyToMany Set<User> members`
3. `Expense`: `id`, `group`, `paidBy`, `description`, `totalAmount`, `settlement`, `createdAt`
4. `ExpenseSplit`: `id`, `expense`, `user`, `owedAmount`

## Core APIs

- `POST /api/auth/register` & `POST /api/auth/login` — Register or login and receive a JWT token
- `POST /api/groups` & `GET /api/groups` — Create a group and list groups you belong to
- `GET /api/groups/{groupId}` & `POST /api/groups/{groupId}/members` — View group details or add a member
- `POST /api/groups/{groupId}/expenses` — Add an expense (equal or custom split inside `@Transactional`)
- `GET /api/groups/{groupId}/simplify` — Runs the greedy two-heap algorithm and returns `{ fromUser, toUser, amount, upiLink }`
- `POST /api/groups/{groupId}/settle` — Records a settlement payment to zero out a debt

## How to Run

### Backend (Quick Demo Mode with H2 + Seeded Data)
```bash
cd backend
./mvnw.cmd spring-boot:run "-Dspring-boot.run.profiles=dev"
```
Demo login: `aarav@settleflow.dev` / `password123`

### Backend (With PostgreSQL)
```bash
docker compose up -d
cd backend
./mvnw.cmd spring-boot:run
```

### Frontend
```bash
cd frontend
npm install
npm run dev
```
Open `http://localhost:5173`.
