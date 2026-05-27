# SecureChat — Real-time Encrypted Messaging Application

A full-stack messaging application featuring real-time communication, end-to-end encryption, and cloud file sharing.

## Features

- **Real-time messaging** via WebSocket (STOMP over SockJS)
- **End-to-end encryption** using Bouncy Castle APIs (RSA-2048 + AES-256-GCM)
- **File sharing** via AWS S3 with pre-signed URLs
- **JWT authentication** with Spring Security
- **React frontend** with client-side cryptography (Web Crypto API)

## Tech Stack

| Layer       | Technology                          |
|-------------|-------------------------------------|
| Backend     | Java 17, Spring Boot 3.2            |
| WebSocket   | Spring WebSocket + STOMP + SockJS   |
| Encryption  | Bouncy Castle 1.77 (RSA + AES-GCM)  |
| File Storage| AWS S3 SDK v2                       |
| Auth        | Spring Security + JWT (jjwt 0.12)   |
| Database    | SQL Server (SSMS 19) + Spring Data JPA |
| Frontend    | React 18, React Router v6           |

## Architecture

```
┌─────────────────────────────────────────────────────────────┐
│                        React Frontend                        │
│  ┌───────────┐  ┌──────────────┐  ┌───────────────────────┐│
│  │  Auth UI  │  │  Chat UI     │  │  cryptoService.js     ││
│  │ Login /   │  │ ConvList /   │  │  (Web Crypto API)     ││
│  │ Register  │  │ ChatWindow   │  │  RSA-OAEP + AES-GCM   ││
│  └───────────┘  └──────────────┘  └───────────────────────┘│
│       │              │  WebSocket (STOMP/SockJS)            │
└───────┼──────────────┼──────────────────────────────────────┘
        │ REST/HTTPS   │  ws://
┌───────▼──────────────▼──────────────────────────────────────┐
│                    Spring Boot Backend                        │
│  ┌──────────────┐  ┌──────────────┐  ┌────────────────────┐│
│  │ AuthController│  │MessageController│ │ FileController    ││
│  └──────┬───────┘  └──────┬───────┘  └────────┬───────────┘│
│         │                 │                    │            │
│  ┌──────▼───────┐  ┌──────▼───────┐  ┌────────▼───────────┐│
│  │  AuthService  │  │MessageService│  │    S3Service       ││
│  │ (Bouncy Castle│  │(STOMP broker)│  │  (AWS S3 SDK v2)   ││
│  │  key gen)     │  └──────────────┘  └────────────────────┘│
│  └──────┬───────┘                                           │
│  ┌──────▼───────────────────────────────────────────────────┐│
│  │              EncryptionService (Bouncy Castle)           ││
│  │  - RSA-2048 key pair generation                          ││
│  │  - AES-256-GCM message encryption/decryption             ││
│  │  - RSA-OAEP key wrapping (SHA-256, MGF1)                 ││
│  └──────────────────────────────────────────────────────────┘│
└─────────────────────────────────────────────────────────────┘
        │                                  │
   ┌────▼────┐                        ┌────▼────┐
   │SQL Server│                        │  AWS S3  │
   └─────────┘                        └─────────┘
```

## Encryption Design

### Key Generation (Bouncy Castle)
When a user registers, the server uses Bouncy Castle to generate an RSA-2048 key pair:
- **Public key** → stored in MySQL, shared with other users for encrypting messages to this user
- **Private key** → returned to the client, stored in `localStorage` — **never sent back to server**

### Message Encryption (Client-side, Web Crypto API)
1. Sender fetches recipient's RSA public key
2. Generates a random **AES-256** session key
3. Encrypts message with **AES-256-GCM** (96-bit IV, 128-bit auth tag)
4. Encrypts AES key with recipient's **RSA-2048 public key** (OAEP + SHA-256)
5. Sends `{ encryptedContent, encryptedKey, iv }` to the server

The server **only stores ciphertext** — it cannot read any message content.

### Message Decryption (Client-side)
1. Recipient fetches encrypted message from server
2. Decrypts AES key using their **RSA private key** (from `localStorage`)
3. Decrypts message content using the recovered AES key

## Project Structure

```
messaging-app/
├── backend/
│   ├── pom.xml
│   └── src/main/java/com/messaging/
│       ├── MessagingApplication.java
│       ├── config/
│       │   ├── WebSocketConfig.java     # STOMP WebSocket setup
│       │   ├── SecurityConfig.java      # Spring Security + CORS
│       │   └── S3Config.java            # AWS S3 beans
│       ├── model/
│       │   ├── User.java
│       │   ├── Conversation.java
│       │   └── Message.java
│       ├── repository/
│       │   ├── UserRepository.java
│       │   ├── ConversationRepository.java
│       │   └── MessageRepository.java
│       ├── dto/                         # Request/Response DTOs
│       ├── security/
│       │   ├── JwtUtil.java
│       │   ├── JwtFilter.java
│       │   └── UserDetailsServiceImpl.java
│       ├── service/
│       │   ├── EncryptionService.java   # Bouncy Castle RSA + AES
│       │   ├── AuthService.java
│       │   ├── MessageService.java      # WebSocket message routing
│       │   └── S3Service.java           # AWS S3 file operations
│       └── controller/
│           ├── AuthController.java
│           ├── MessageController.java   # REST + @MessageMapping
│           ├── UserController.java
│           └── FileController.java
└── frontend/
    └── src/
        ├── context/AuthContext.jsx      # JWT + private key storage
        ├── services/
        │   ├── authService.js
        │   ├── cryptoService.js         # Web Crypto API (E2E)
        │   ├── webSocketService.js      # STOMP client
        │   └── messageService.js
        └── components/
            ├── Login.jsx / Register.jsx
            ├── Chat.jsx                 # Main layout
            ├── ConversationList.jsx     # Sidebar + user search
            └── ChatWindow.jsx          # Messages + file upload
```

## Setup & Running

### Prerequisites
- Java 17+
- Node.js 18+
- SQL Server (Express or Developer edition) + SSMS 19

### 1. Database Setup
In SSMS or `sqlcmd`, run:
```sql
CREATE DATABASE messaging_db;

CREATE LOGIN messaging_user WITH PASSWORD = 'YourChosenPassword';

USE messaging_db;
CREATE USER messaging_user FOR LOGIN messaging_user;
ALTER ROLE db_owner ADD MEMBER messaging_user;
```

### 2. Backend Configuration
Copy the example and fill in your credentials:
```bash
cp backend/src/main/resources/application.properties.example \
   backend/src/main/resources/application.properties
```
Then edit `backend/src/main/resources/application.properties` and set:
```properties
spring.datasource.password=YourChosenPassword
jwt.secret=<random 64-char hex string — run: openssl rand -hex 32>
```
AWS S3 is disabled by default (`aws.enabled=false`). Leave it as-is unless you want file sharing.

### 3. Run Backend
```bash
cd backend
mvn spring-boot:run
```
Backend starts on `http://localhost:8080`

### 4. Run Frontend
```bash
cd frontend
npm install
npm start
```
Frontend starts on `http://localhost:3000`

## API Endpoints

| Method | Endpoint                              | Description                    |
|--------|---------------------------------------|--------------------------------|
| POST   | /api/auth/register                    | Register + get RSA key pair    |
| POST   | /api/auth/login                       | Login + get private key        |
| GET    | /api/messages/conversations           | Get user's conversations       |
| GET    | /api/messages/conversation/{id}       | Get messages (encrypted)       |
| POST   | /api/messages/send                    | Send encrypted message         |
| GET    | /api/users/search?query=...           | Search users                   |
| POST   | /api/files/upload                     | Upload file to S3              |
| GET    | /api/files/presigned-url?s3Key=...    | Get fresh pre-signed URL       |
| WS     | /ws (STOMP)                           | WebSocket endpoint             |
| WS     | /app/chat.send                        | Send message via WebSocket     |

## WebSocket Flow

```
Client A                    Server                    Client B
   │──── STOMP CONNECT ─────►│                            │
   │     (Bearer token)       │                            │
   │◄─── CONNECTED ───────────│                            │
   │                          │◄──── STOMP CONNECT ────────│
   │─── /app/chat.send ──────►│                            │
   │    {encryptedContent,    │──/user/B/queue/messages───►│
   │     encryptedKey, iv}    │  (real-time delivery)      │
```
