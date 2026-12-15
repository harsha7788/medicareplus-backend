# MediCare Plus – Online Pharmacy (Backend)

REST API for an online pharmacy: medicine catalogue, cart and orders, prescription upload, online payment and doctor consultation chat.

**Live demo:** https://medicareplus-frontend.vercel.app
**Frontend code:** https://github.com/harsha7788/medicareplus-frontend

> The backend runs on a free plan, so the first request after a period of inactivity can take about a minute.

## Tech stack
- Java, Spring Boot, Spring Data JPA (Hibernate)
- Spring Security with JWT authentication
- MySQL (TiDB Cloud in production)
- Razorpay payments (test mode)
- Docker, deployed on Render

## Features
- User signup and login (JWT), role-based access for customers and admin
- Medicine catalogue with search and stock management
- Cart and checkout with Cash on Delivery or online payment
- Prescription upload for Rx medicines
- Admin dashboard: order status updates (Confirmed, Packed, Shipped, Delivered), medicine management
- Doctor consultation chat

## Run locally
1. Install Java and MySQL.
2. Set these environment variables: `DB_PASSWORD`, `JWT_SECRET`, `ADMIN_PASSWORD`.
3. Run `./mvnw spring-boot:run`. The API starts on port 5000.

## Deployment
Backend on Render (Docker), database on TiDB Cloud, frontend on Vercel. All secrets are set as environment variables and are not stored in the code.
