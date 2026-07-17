# ProctorX Project Presentation Guide

## 1. Project Title

**ProctorX - Secure Online Examination System**

ProctorX is a full-stack web application for conducting online exams with role-based access, exam management, student attempts, proctoring warnings, result calculation, certificate generation, and admin controls.

Use this one-line introduction in your PPT:

> ProctorX is a secure online examination platform that helps admins, teachers, and students manage exams from registration to result publication, with proctoring support to reduce unfair activity.

## 2. Problem Statement

Traditional examination systems face these problems:

- Physical exams need classrooms, invigilators, printed papers, and manual checking.
- Online exams are convenient, but they create risks like tab switching, camera blocking, and impersonation.
- Teachers need a simple way to create exams, manage questions, publish exams, and view results.
- Students need a clean interface to take exams and view results.
- Admins need control over users, system settings, certificates, subjects, and monitoring options.

ProctorX solves these issues by providing a centralized online examination system with authentication, role-based dashboards, automated result calculation, warning-based proctoring, and certificate generation.

## 3. Main Objectives

- Provide secure login and registration for students and teachers.
- Allow admins to approve/deactivate users and manage system-wide settings.
- Allow teachers to create exams, add questions, publish exams, view results, export reports, and review proctoring logs.
- Allow students to see available exams, start exams, save answers, submit exams, view results, and download certificates.
- Record suspicious behavior during exams, such as tab switching, window blur, fullscreen exit, camera stop, and suspicious movement.
- Auto-submit an exam when warning limits are reached, based on admin settings.

## 4. Technology Stack

| Layer | Technology Used | Purpose |
| --- | --- | --- |
| Frontend | React 18 | Builds the user interface |
| Frontend Build Tool | Vite | Fast development server and production build |
| Styling | Tailwind CSS | Responsive UI styling |
| Routing | React Router | Page navigation and protected routes |
| Backend | Java 17 | Server-side business logic |
| Web Layer | Jakarta Servlet API | API endpoints using servlets |
| Build Tool | Maven | Builds backend WAR file |
| Database | MySQL | Stores users, exams, questions, attempts, results, logs |
| Connection Pool | HikariCP | Efficient database connections |
| Security | BCrypt | Password hashing |
| Email | JavaMail | Result/certificate/reset email support |
| PDF | Custom PDF generation / iText dependency | Certificate support |
| Deployment Mode | Jetty Maven Plugin | Runs backend locally on port 8081 |

## 5. High-Level Architecture

The project has three main parts:

1. **React frontend** in `client/`
2. **Java servlet backend** in `src/main/java/com/proctorx/`
3. **MySQL database schema** in `database/schema.sql`

Basic flow:

```text
User Browser
  -> React Pages and Components
  -> Frontend Service Files
  -> Java Servlet API Endpoints
  -> DAO and Service Layer
  -> MySQL Database
```

Example:

```text
Student clicks "Submit Exam"
  -> client/src/services/studentService.js
  -> /api/student/attempts/{attemptId}/submit
  -> StudentExamServlet
  -> StudentDAO.submitAttempt()
  -> exam_attempts and student_answers tables
  -> result returned to frontend
```

## 6. Folder Structure Explanation

| Folder/File | Explanation |
| --- | --- |
| `client/` | React frontend application |
| `client/src/App.jsx` | Main frontend routing file |
| `client/src/pages/` | Main screens like Login, Admin Dashboard, Teacher Dashboard, Student Dashboard |
| `client/src/services/` | API calling layer for auth, admin, teacher, and student modules |
| `client/src/components/` | Reusable UI and layout components |
| `src/main/java/com/proctorx/servlet/` | Backend API controllers using Java servlets |
| `src/main/java/com/proctorx/dao/` | Database access classes |
| `src/main/java/com/proctorx/service/` | Business logic services like auth, proctoring, certificates |
| `src/main/java/com/proctorx/model/` | Java model classes |
| `src/main/java/com/proctorx/util/` | Utility classes for database and email |
| `src/main/webapp/WEB-INF/web.xml` | Servlet and filter URL mappings |
| `database/schema.sql` | MySQL database tables |
| `pom.xml` | Backend Maven configuration |
| `client/package.json` | Frontend npm dependencies and scripts |
| `start-backend.cmd` / `start-frontend.cmd` | Quick start scripts |

## 7. User Roles

### Admin

Admin is responsible for system control.

Main admin features:

- View dashboard statistics.
- Manage students and teachers.
- Approve or deactivate accounts.
- Change user roles.
- Manage subjects.
- Configure system settings:
  - Camera enabled/disabled
  - Result email enabled/disabled
  - Certificate enabled/disabled
  - Certificate email enabled/disabled
  - Result visibility
  - Maximum warnings
  - Auto-submit enabled/disabled
- View certificates and email logs.
- Export exam results.

Important files:

- Frontend: `client/src/pages/AdminDashboard.jsx`
- API service: `client/src/services/adminService.js`
- Backend: `src/main/java/com/proctorx/servlet/AdminServlet.java`
- DAO: `src/main/java/com/proctorx/dao/AdminDAO.java`

### Teacher

Teacher is responsible for creating and managing exams.

Main teacher features:

- View teacher dashboard.
- Create exams with title, description, subject, duration, marks, start time, and end time.
- Add MCQ questions.
- Use question bank.
- Publish exams.
- View exam results.
- View student answer details.
- View analytics.
- Export results.
- Check proctoring logs.
- See missed students and grant reattempts.

Important files:

- Frontend pages: `client/src/pages/teacher/`
- API service: `client/src/services/teacherService.js`
- Backend: `ExamServlet`, `QuestionServlet`, `QuestionBankServlet`, `ResultsServlet`, `ExamAnalyticsServlet`
- DAO: `TeacherDAO`, `QuestionDAO`, `ResultDAO`, `ExamAnalyticsDAO`

### Student

Student is responsible for taking exams.

Main student features:

- View available exams.
- Enter exam lobby.
- Start or resume an exam attempt.
- Answer MCQ questions.
- Auto-save answers.
- Submit exam.
- View result.
- View/download certificate if passed and enabled.
- Be monitored during exam through proctoring supervisor.

Important files:

- Frontend pages: `client/src/pages/student/`
- API service: `client/src/services/studentService.js`
- Backend: `StudentExamServlet`, `AnswerServlet`, `ResultServlet`, `ProctoringServlet`, `DownloadCertificateServlet`
- DAO: `StudentDAO`, `ProctoringLogDAO`, `CertificateDAO`

## 8. Authentication and Security

Authentication includes:

- Email/password login.
- Google login/register support.
- Session/user validation through `/api/auth/me`.
- Role-based protected frontend routes.
- Backend session filtering using `SessionFilter`.
- Password hashing with BCrypt.
- Teacher registration creates inactive teacher accounts until admin approval.
- Admin accounts cannot be created from public registration.

Important files:

- `client/src/context/AuthContext.jsx`
- `client/src/components/ProtectedRoute.jsx`
- `client/src/services/authService.js`
- `src/main/java/com/proctorx/service/AuthService.java`
- `src/main/java/com/proctorx/servlet/SessionFilter.java`

Presentation explanation:

> For security, plain passwords are never stored. During registration the password is hashed using BCrypt, and during login the entered password is compared with the stored hash. Protected pages are also separated by user role, so students cannot access teacher or admin dashboards.

## 9. Exam Creation Workflow

Teacher workflow:

1. Teacher logs in.
2. Teacher creates an exam.
3. Teacher selects or adds a subject.
4. Teacher enters duration, total marks, pass marks, start time, and end time.
5. Teacher adds questions manually or imports from question bank.
6. Teacher publishes the exam.
7. Published exam becomes visible to eligible students.

Important files:

- `client/src/pages/teacher/CreateExam.jsx`
- `client/src/pages/teacher/ExamList.jsx`
- `client/src/pages/teacher/ExamQuestions.jsx`
- `src/main/java/com/proctorx/servlet/ExamServlet.java`
- `src/main/java/com/proctorx/dao/TeacherDAO.java`

## 10. Student Exam Workflow

Student workflow:

1. Student logs in.
2. Student dashboard shows available exams.
3. Student enters exam lobby.
4. Student starts the exam.
5. Backend creates or resumes an attempt.
6. Questions are loaded.
7. Student answers questions.
8. Answers are auto-saved.
9. Student submits final answers.
10. Backend calculates score and marks attempt as submitted.
11. Student views result and certificate if eligible.

Important files:

- `client/src/pages/student/Dashboard.jsx`
- `client/src/pages/student/ExamLobby.jsx`
- `client/src/pages/student/ExamRoom.jsx`
- `client/src/pages/student/ResultPage.jsx`
- `src/main/java/com/proctorx/servlet/StudentExamServlet.java`
- `src/main/java/com/proctorx/dao/StudentDAO.java`

## 11. Proctoring System

ProctorX includes browser-based proctoring.

It detects:

- Tab switch
- Window blur
- Fullscreen exit
- Copy/paste/context menu attempts
- Camera stopped
- Suspicious camera movement

Frontend file:

- `client/src/pages/student/ProctoringSupervisor.jsx`

Backend files:

- `src/main/java/com/proctorx/service/ProctoringService.java`
- `src/main/java/com/proctorx/servlet/ProctoringServlet.java`
- `src/main/java/com/proctorx/dao/ProctoringLogDAO.java`

Database table:

- `proctoring_logs`

How it works:

1. The student starts an exam.
2. The exam screen enters fullscreen.
3. Browser events are monitored.
4. If suspicious activity happens, a warning is shown.
5. The event is sent to backend and saved in `proctoring_logs`.
6. If warnings reach the configured limit, backend can auto-submit the attempt.

Presentation explanation:

> The proctoring system does not depend only on the frontend. Every warning is sent to the backend and saved in the database. If warning count reaches the admin-defined maximum, the backend can automatically submit the exam.

## 12. Result and Certificate System

After exam submission:

- Backend checks selected answers with correct answers.
- Score is calculated.
- Attempt status is changed from `IN_PROGRESS` to `SUBMITTED` or `AUTO_SUBMITTED`.
- Result can be shown to student if result visibility is enabled.
- If certificate generation is enabled and student passes, certificate is generated.
- Result and certificate email can also be enabled from admin settings.

Important files:

- `client/src/pages/student/ResultPage.jsx`
- `client/src/pages/student/CertificatePage.jsx`
- `src/main/java/com/proctorx/service/ResultNotificationService.java`
- `src/main/java/com/proctorx/service/CertificateService.java`
- `src/main/java/com/proctorx/servlet/DownloadCertificateServlet.java`

Database tables:

- `exam_attempts`
- `student_answers`
- `certificates`
- `email_logs`

## 13. Database Tables

| Table | Purpose |
| --- | --- |
| `users` | Stores admin, teacher, and student accounts |
| `subjects` | Stores subject names and status |
| `exams` | Stores exam details, timing, marks, and publish status |
| `questions` | Stores exam questions and question bank questions |
| `exam_attempts` | Stores student exam attempts and scores |
| `exam_reattempt_grants` | Stores teacher/admin approved reattempt windows |
| `student_answers` | Stores selected answers for each attempt |
| `proctoring_logs` | Stores suspicious activity events |
| `system_settings` | Stores admin settings |
| `certificates` | Stores generated certificate records |
| `email_logs` | Stores email sending records |
| `password_reset_tokens` | Stores password reset tokens and OTP |
| `audit_log` | Stores important admin/system actions |

## 14. Important API Routes

### Auth APIs

| API | Purpose |
| --- | --- |
| `/api/auth/register` | Register teacher/student |
| `/api/auth/login` | Login |
| `/api/auth/google` | Google authentication |
| `/api/auth/me` | Get current user |
| `/api/auth/logout` | Logout |
| `/api/auth/forgot-password` | Start password reset |
| `/api/auth/reset-password` | Validate/reset password |

### Admin APIs

| API | Purpose |
| --- | --- |
| `/api/admin/dashboard` | Admin dashboard data |
| `/api/admin/settings` | View/update system settings |
| `/api/admin/users` | Manage users |
| `/api/admin/exams` | View exams |
| `/api/admin/subjects` | Manage subjects |
| `/api/admin/email-logs` | View/clear email logs |
| `/api/admin/certificates` | View certificate records |

### Teacher APIs

| API | Purpose |
| --- | --- |
| `/api/teacher/dashboard` | Teacher dashboard |
| `/api/teacher/exams` | List/create exams |
| `/api/teacher/exams/{id}` | View/update exam |
| `/api/teacher/exams/{id}/publish` | Publish exam |
| `/api/teacher/exams/{id}/questions` | Add/list questions |
| `/api/teacher/exams/{id}/results` | View results |
| `/api/teacher/analytics?examId=` | Exam analytics |
| `/api/teacher/proctor-logs?attemptId=` | Proctoring logs |
| `/api/teacher/question-bank` | Question bank |

### Student APIs

| API | Purpose |
| --- | --- |
| `/api/student/exams/available` | List available exams |
| `/api/student/exams/{id}/start` | Start/resume exam |
| `/api/student/attempts` | Attempt history |
| `/api/student/attempts/{id}/answer` | Save answer |
| `/api/student/attempts/{id}/submit` | Submit exam |
| `/api/student/attempts/{id}/result` | View result |
| `/api/student/attempts/{id}/proctoring-event` | Save proctoring event |
| `/api/student/certificates/{attemptId}` | Get certificate info |
| `/api/student/certificate?id=` | Download certificate |

## 15. Suggested PPT Slide Structure

### Slide 1: Title

Title: **ProctorX - Secure Online Examination System**

Add:

- Your name
- Course/subject
- College name
- Date

Speaker line:

> Good morning. My project is ProctorX, a secure online examination system designed for admins, teachers, and students.

### Slide 2: Problem Statement

Add:

- Manual exams take time and resources.
- Online exams need better monitoring.
- Teachers need easy exam and result management.
- Students need a smooth online exam interface.

Speaker line:

> The main problem is that online exams are convenient, but they need security, automation, and easy management.

### Slide 3: Objectives

Add:

- Secure authentication
- Role-based dashboards
- Exam creation and publishing
- Student exam attempt flow
- Proctoring warning system
- Result and certificate generation

### Slide 4: Technology Stack

Add a table:

- React + Vite frontend
- Java Servlet backend
- MySQL database
- Maven build
- BCrypt security
- JavaMail email support

### Slide 5: System Architecture

Add this diagram:

```text
React UI -> API Services -> Java Servlets -> DAO/Services -> MySQL
```

Explain:

> The frontend handles user interaction, services call APIs, servlets process requests, DAO classes talk to MySQL, and service classes handle business logic.

### Slide 6: User Roles

Add three columns:

- Admin: manages users, settings, subjects, certificates.
- Teacher: creates exams, questions, results, analytics.
- Student: takes exams, submits answers, views results/certificates.

### Slide 7: Admin Module

Add:

- User approval/deactivation
- Subject management
- System settings
- Email and certificate monitoring
- Result export

### Slide 8: Teacher Module

Add:

- Create exam
- Add questions
- Question bank
- Publish exam
- Results and analytics
- Proctoring logs
- Reattempt grants

### Slide 9: Student Module

Add:

- Available exams
- Exam lobby
- Exam room
- Auto-save answers
- Submit exam
- Result and certificate

### Slide 10: Proctoring System

Add:

- Fullscreen monitoring
- Tab switch detection
- Window blur detection
- Camera monitoring
- Suspicious movement detection
- Auto-submit after maximum warnings

### Slide 11: Database Design

Add key tables:

- `users`
- `exams`
- `questions`
- `exam_attempts`
- `student_answers`
- `proctoring_logs`
- `certificates`
- `system_settings`

### Slide 12: Demo Flow

Recommended live demo:

1. Login as admin and show settings.
2. Login as teacher and create/publish exam.
3. Login as student and attempt exam.
4. Trigger one proctoring warning by switching tab.
5. Submit exam.
6. Show result/certificate.
7. Show teacher result/proctor logs.

### Slide 13: Advantages

Add:

- Saves manual work.
- Centralized exam management.
- Role-based access.
- Automated scoring.
- Proctoring logs improve trust.
- Certificate support.
- Reattempt support for missed students.

### Slide 14: Limitations

Add honestly:

- Browser-based proctoring cannot be as strict as a dedicated proctoring tool.
- Camera movement detection is lightweight.
- Internet and browser permissions are required.
- More advanced AI face detection can be added in the future.

### Slide 15: Future Scope

Add:

- Face recognition and identity verification.
- Plagiarism detection for descriptive answers.
- Live teacher monitoring dashboard.
- Mobile app.
- Question paper import from Excel/PDF.
- Advanced analytics charts.
- Cloud deployment.
- Payment/subscription module for institutions.

### Slide 16: Conclusion

Add:

> ProctorX provides a complete online exam lifecycle from exam creation to secure attempt monitoring, result calculation, and certificate generation. It reduces manual effort and improves the reliability of online assessments.

## 16. What to Add More Before Presentation

If you have time before tomorrow, add these to your PPT:

- Screenshots of Login, Admin Dashboard, Teacher Exam List, Create Exam, Student Exam Room, Result Page, and Certificate Page.
- One system architecture diagram.
- One database relationship diagram.
- One workflow diagram for student exam attempt.
- One workflow diagram for proctoring warning to auto-submit.
- A short demo video backup in case live demo fails.
- Test users written on a hidden slide:
  - Admin email/password
  - Teacher email/password
  - Student email/password

## 17. Best Demo Script

Use this exact flow:

1. **Start with login page**
   - Say: "The system begins with secure role-based login."

2. **Show admin dashboard**
   - Say: "Admin controls the platform, manages users, and configures exam security settings."

3. **Show teacher dashboard**
   - Say: "Teacher can create exams, add questions, publish exams, and monitor results."

4. **Create or open an exam**
   - Say: "An exam contains time window, duration, marks, pass marks, and MCQ questions."

5. **Show student dashboard**
   - Say: "Student can only see exams that are available for them."

6. **Start exam**
   - Say: "When exam starts, the system creates an attempt and loads questions."

7. **Show proctoring**
   - Say: "During the attempt, the proctoring supervisor watches browser and camera behavior."

8. **Submit exam**
   - Say: "After submission, backend calculates score automatically."

9. **Show result**
   - Say: "Student gets result, and if eligible, a certificate can be generated."

10. **Show teacher result page**
   - Say: "Teacher can later review the attempt, score, and proctoring logs."

## 18. Common Presentation Questions and Answers

### Q1. Why did you choose React?

React helps build reusable UI components and makes it easy to create role-based dashboards and dynamic exam screens.

### Q2. Why did you use Java Servlet backend?

Servlets provide direct control over HTTP APIs and are suitable for a Java web application using Maven and WAR deployment.

### Q3. How is password security handled?

Passwords are hashed using BCrypt before storing them in the database. The original password is never saved.

### Q4. How does role-based access work?

Frontend uses protected routes, and backend uses session filtering. Admin, teacher, and student routes are separated.

### Q5. What happens if a student switches tabs?

The frontend detects tab switch using browser visibility events, sends a warning to backend, and the backend stores it in `proctoring_logs`.

### Q6. What happens after maximum warnings?

If auto-submit is enabled, backend changes the attempt status and submits the exam automatically.

### Q7. How are results calculated?

The backend compares selected options with correct options, calculates marks, stores score in `exam_attempts`, and returns result data.

### Q8. Can teachers see suspicious activity?

Yes. Teachers can open proctoring logs for attempts and review recorded suspicious events.

### Q9. How are certificates generated?

If certificates are enabled and the student passes, the backend generates a certificate PDF and stores the certificate record.

### Q10. What is the use of system settings?

System settings allow admin to control features such as camera monitoring, result visibility, maximum warnings, auto-submit, and certificate/email options.

### Q11. What is the question bank?

Question bank lets teachers save reusable questions and import them into exams later.

### Q12. What is reattempt grant?

If a student misses an exam or needs another chance, a teacher/admin can grant a new time window for reattempt.

### Q13. Is the system fully secure against cheating?

It improves exam security through browser and camera-based warnings, but no browser-only system is perfect. Future upgrades can add face recognition, screen recording, and live monitoring.

### Q14. What are the main database tables?

The main tables are `users`, `exams`, `questions`, `exam_attempts`, `student_answers`, `proctoring_logs`, `system_settings`, and `certificates`.

### Q15. What is your future scope?

Future scope includes AI face recognition, live monitoring, mobile app, descriptive answer checking, cloud deployment, and advanced analytics.

## 19. Short 2-Minute Explanation

Use this when the teacher asks you to explain quickly:

> ProctorX is a secure online examination system built using React, Java Servlets, and MySQL. It has three roles: admin, teacher, and student. Admin manages users, subjects, certificates, and security settings. Teacher creates exams, adds questions, publishes exams, checks results, analytics, and proctoring logs. Student can view available exams, start an exam, answer questions, submit the attempt, and view results or certificates. During the exam, the system detects suspicious events like tab switching, window blur, fullscreen exit, camera stop, and suspicious movement. These events are stored in the database, and if warning limits are crossed, the attempt can be auto-submitted. The backend calculates scores automatically and can generate certificates for passed students. So the project covers the complete online exam lifecycle from exam creation to secure monitoring and result generation.

## 20. Long 5-Minute Explanation

Use this for your main presentation:

> ProctorX is a full-stack secure online examination platform. The main goal of this project is to reduce the manual effort of examination management and make online exams more reliable. The system is divided into three major roles: admin, teacher, and student.
>
> The admin controls the entire platform. Admin can manage users, approve teacher accounts, deactivate accounts, manage subjects, view certificates and email logs, and configure settings like camera monitoring, result visibility, maximum warnings, and auto-submit.
>
> The teacher module is used to create and manage exams. A teacher can create an exam with title, subject, duration, marks, pass marks, and timing. The teacher can add MCQ questions manually or use the question bank. After the exam is ready, the teacher publishes it so students can attempt it. After students submit, the teacher can view results, analytics, proctoring logs, missed students, and also grant reattempts.
>
> The student module is used for taking exams. Students can see available exams, enter the lobby, start the exam, answer questions, and submit. Answers are saved during the attempt. After submission, the backend calculates the score and shows the result. If certificate generation is enabled and the student passes, a certificate is generated.
>
> The most important feature is proctoring. During the exam, the frontend monitors tab switches, window blur, fullscreen exit, camera stopping, and suspicious movement. Each suspicious event is sent to the backend and stored in the proctoring logs table. If the number of warnings reaches the configured maximum, the backend can auto-submit the exam.
>
> Technically, the frontend is built with React and Vite. The backend is built with Java Servlets and Maven. MySQL is used for data storage. The backend uses DAO classes for database operations and service classes for business logic like authentication, proctoring, certificate generation, and result notification. Passwords are stored securely using BCrypt hashing. Overall, ProctorX provides a complete exam workflow from registration and exam creation to proctored attempt, result calculation, and certificate generation.

## 21. Files to Mention in PPT

| Feature | File |
| --- | --- |
| Main routing | `client/src/App.jsx` |
| Login/register API calls | `client/src/services/authService.js` |
| Teacher API calls | `client/src/services/teacherService.js` |
| Student API calls | `client/src/services/studentService.js` |
| Admin API calls | `client/src/services/adminService.js` |
| Admin page | `client/src/pages/AdminDashboard.jsx` |
| Teacher pages | `client/src/pages/teacher/` |
| Student pages | `client/src/pages/student/` |
| Proctoring frontend | `client/src/pages/student/ProctoringSupervisor.jsx` |
| API mappings | `src/main/webapp/WEB-INF/web.xml` |
| Auth logic | `src/main/java/com/proctorx/service/AuthService.java` |
| Proctoring logic | `src/main/java/com/proctorx/service/ProctoringService.java` |
| Certificate logic | `src/main/java/com/proctorx/service/CertificateService.java` |
| Database schema | `database/schema.sql` |

## 22. PPT Design Tips

- Keep each slide short: 4 to 6 bullet points only.
- Use screenshots instead of too much text.
- Use one architecture diagram and one workflow diagram.
- For live demo, keep test accounts ready.
- Keep backup screenshots in case the app or database does not start.
- Do not explain every file in PPT; explain only major modules.
- Mention limitations honestly. This makes the presentation stronger.

## 23. Final Conclusion

ProctorX is a complete online examination platform with secure authentication, admin control, teacher exam management, student exam attempts, proctoring logs, automated result calculation, and certificate support. The project demonstrates practical full-stack development using React, Java Servlets, Maven, and MySQL, and it can be extended further with advanced AI-based proctoring and cloud deployment.
