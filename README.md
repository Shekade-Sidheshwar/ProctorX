# ProctorX

ProctorX is a secure online examination system built with a Java Servlet backend, MySQL database, and React + Vite frontend. It supports admin, teacher, and student workflows for exam creation, question management, proctored exam attempts, automatic scoring, results, and certificates.

## Tech Stack

- Backend: Java 17, Jakarta Servlets, Maven, Jetty
- Frontend: React 18, Vite, Tailwind CSS
- Database: MySQL
- Security: BCrypt password hashing, role-based access
- Other: HikariCP connection pooling, JavaMail, iText PDF certificates

## Project Structure

```text
ProctorX/
+-- client/                 React + Vite frontend
+-- database/schema.sql     MySQL database schema
+-- docs/                   Presentation/project documentation
+-- src/main/java/          Java backend source
+-- src/main/resources/     Backend runtime configuration
+-- src/main/webapp/        Servlet web app files
+-- tools/                  Utility scripts
+-- pom.xml                 Maven backend configuration
+-- package.json            Workspace helper scripts
```

## Requirements

- Java 17 or newer
- Node.js 18 or newer
- npm 10 or newer
- MySQL Server 8.x recommended
- Maven 3.9 or newer

## Database Setup

1. Start MySQL.
2. Create the database and tables:

```sql
SOURCE database/schema.sql;
```

If your MySQL client is already inside the project folder, the command above works directly. Otherwise, use the full path to `database/schema.sql`.

The default database name is:

```text
proctorx_db
```

## Backend Configuration

The backend reads database settings from environment variables:

```powershell
$env:PROCTORX_JDBC_URL="jdbc:mysql://localhost:3306/proctorx_db?useSSL=false&serverTimezone=UTC&allowPublicKeyRetrieval=true"
$env:PROCTORX_DB_USER="root"
$env:PROCTORX_DB_PASSWORD="your_mysql_password"
```

Email settings are read from `src/main/resources/config.properties`. Fill these only if you want password reset/result/certificate emails:

```properties
smtp.host=smtp.gmail.com
smtp.port=587
smtp.user=your_email@gmail.com
smtp.password=your_gmail_app_password
smtp.ssl=false
```

Do not commit real email passwords or database passwords.

## Google Login Setup

Google login is optional. Create a Google OAuth Web Client ID in Google Cloud Console, then set it for both backend and frontend.

Backend:

```powershell
$env:GOOGLE_CLIENT_ID="your_google_oauth_client_id"
```

Frontend:

```powershell
Copy-Item client\.env.example client\.env
```

Update `client/.env`:

```text
VITE_GOOGLE_CLIENT_ID=your_google_oauth_client_id
```

For local development, add this authorized JavaScript origin in Google Cloud Console:

```text
http://127.0.0.1:5174
```

## Install Dependencies

Frontend dependencies:

```powershell
npm --prefix client install
```

Backend dependencies are downloaded by Maven during build/run.

## Run The Project

Start the backend in one terminal:

```powershell
.\start-backend.ps1
```

Backend URL:

```text
http://127.0.0.1:8081
```

Start the frontend in another terminal:

```powershell
.\start-frontend.ps1
```

Frontend URL:

```text
http://127.0.0.1:5174
```

You can also start both with:

```powershell
npm start
```

## Build

Build backend and frontend:

```powershell
npm run build
```

Build backend only:

```powershell
npm run build:backend
```

Build frontend only:

```powershell
npm run build:frontend
```

## Admin Password Reset

Passwords are stored as BCrypt hashes, so they cannot be decoded. To reset an admin password, generate or use a BCrypt hash and update the admin user by `id`:

```sql
SELECT id, name, email, role FROM users WHERE role = 'ADMIN';

UPDATE users
SET password_hash = 'your_bcrypt_hash'
WHERE id = YOUR_ADMIN_ID;
```

## GitHub Upload Checklist

Before pushing to GitHub:

```powershell
git init
git add .
git commit -m "Initial ProctorX project"
git branch -M main
git remote add origin https://github.com/YOUR_USERNAME/YOUR_REPOSITORY.git
git push -u origin main
```

Make sure these files/folders are not committed:

- `client/node_modules/`
- `client/dist/`
- `target/`
- `.m2/`
- `.m2repo/`
- `.env`
- log files
- generated certificate PDFs
