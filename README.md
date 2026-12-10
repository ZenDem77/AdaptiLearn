# AdaptiLearn

AdaptiLearn is a Spring Boot REST API with a React/Vite workspace for managing the entities in the project class diagram.

The student workspace includes a starter math question bank: Number & Operations, Algebra & Patterns, and Geometry & Data. Each topic has Foundation, Growing, and Challenge tiers with grade-band and skill tags, and draws 10 questions from a 12-question pool per tier. The bank includes representative elementary, middle-school, and high-school skills; it is not a comprehensive or standards-aligned K-12 curriculum.

Students start each topic at the Growing tier. After a submitted 10-question attempt, a score below 60% moves that topic down one tier, a score above 80% moves it up one tier, and scores from 60% through 80% leave it unchanged. The tier is bounded at Foundation and Challenge, and progress is tracked independently for each topic. Unanswered questions earn no points and remain in the total possible score.

Lesson-linked quizzes use the same adaptive thresholds independently for each student and quiz. A student's first attempt starts at Growing; each subsequent attempt starts at the level recommended by their previous score.

## Requirements

- JDK 17 or newer (the Maven project targets Java 17)
- Node.js 20.19+ or 22.12+
- XAMPP with its MySQL service enabled

## Run locally

1. Start the backend from the repository root:

   ```powershell
   $env:JAVA_HOME = "C:\path\to\your\jdk-17-or-newer"
   $env:PATH = "$env:JAVA_HOME\bin;$env:PATH"
   .\mvnw.cmd spring-boot:run
   ```

   Replace the example path with the installed JDK directory (the system `java` command must use Java 17 or newer). Start MySQL from the XAMPP Control Panel first. The API starts at `http://localhost:8080` and connects to the `adaptilearn` database on `localhost:3306`; MySQL creates that database automatically if it does not exist. XAMPP's default `root` account with a blank password is used.

2. In another terminal, start the frontend:

   ```powershell
   cd adaptilearn-frontend
   npm install
   npm run dev
   ```

   Open `http://localhost:5173`. Vite forwards `/api` requests to the backend.

3. Optional frontend checks:

   ```powershell
   npm run lint
   npm run build
   ```

## Configure MySQL credentials

If your XAMPP MySQL uses a different port or password, set these environment variables before starting Spring Boot:

```powershell
$env:DATABASE_URL = "jdbc:mysql://localhost:3307/adaptilearn?createDatabaseIfNotExist=true"
$env:DATABASE_USERNAME = "root"
$env:DATABASE_PASSWORD = "<your-local-mysql-password>"
.\mvnw.cmd spring-boot:run
```

The schema is managed with Hibernate `ddl-auto=update`; use migrations before production deployment. On startup, the legacy `progress` table is renamed to `student_lesson_skill_progress` without dropping its rows. If both tables exist and the new table already contains data, startup stops rather than discard either table.

## API resources

Each resource supports list, get-by-ID, update, and delete routes. All `/api/**` routes require a signed-in session except registration, login, and CSRF-token retrieval. Create resources with `POST /api/{resource}`, except users, which are created with `POST /api/users/register` so passwords are hashed:

- `users` (registration and login are also available at `/api/users/register` and `/api/users/login`)
- `classrooms`
- `lessons`
- `quizzes`
- `adaptive-rules`
- `questions`
- `progress`
- `attempts`
- `notifications`

Classrooms accept `studentIds` to enroll students. Lessons require `teacherId` and `classroomId`; quizzes require `lessonId`; adaptive rules require `quizId`; questions require `quizId`; progress requires `userId` and `lessonId`; attempts require `studentId`, `quizId`, difficulty, and an answers map; notifications require `userId`.

Questions may be filtered with `quizId` and `difficulty`; lessons, quizzes, progress, attempts, and notifications support their corresponding owner/parent query parameters. Student question-list responses omit correct answers; teachers retain the answer key in the management API.

Lessons keep their existing optional text content and can also have one optional PDF attachment. Teachers can replace or remove an attachment when editing a lesson. PDFs are limited to 3 MiB and stored privately under `./data/lesson-files` by default; set `LESSON_STORAGE_DIRECTORY` to use another persistent directory. Students can open lesson materials from a lesson quiz card, read any text content, preview the PDF, or download it. PDFs are served as provided; the application does not extract text or run OCR. `GET /api/lessons/{id}/document` serves the PDF inline; add `?download=true` for an attachment download. Both lesson details and PDF access are limited to the owning teacher or students enrolled in the lesson's classroom.

Student quiz endpoints:

- `GET /api/learning/quizzes` returns the three premade quizzes, question pools without answer keys, and each student's current tier.
- `POST /api/learning/attempts` scores a student's selected 10 questions and records the result. The authenticated student identity is used; clients cannot choose another student's ID.
- `GET /api/learning/lesson-quizzes` returns quizzes linked to lessons, with question pools that omit answer keys.
- `POST /api/learning/lesson-attempts` scores all questions at the selected difficulty and records the attempt's score and completion time for the authenticated student and linked lesson.
- `GET /api/learning/lesson-progress` returns each accessible lesson's progress across its published quizzes. Each quiz has three level milestones; passing a level uses the quiz's lower adaptive threshold, and the highest passed level is retained across retakes. Passing Growing or Challenge on the first attempt also credits the lower levels.

Teacher-created lesson quizzes must include an adaptive rule and at least one Foundation, Growing, and Challenge question before they can be created, edited, or published. They are saved as unpublished drafts and remain hidden from students until published from the teacher's Quizzes actions. Teachers must unpublish a quiz before editing its questions, choices, or correct answers. Once a student has submitted an attempt, a published quiz cannot be unpublished, and the quiz or its questions can no longer be edited or deleted. Existing lesson quizzes remain published. Premade quizzes cannot be edited, published, unpublished, or deleted.

Question, quiz, and generic attempt create/update/delete endpoints are teacher-only. Custom quizzes continue to use the lesson relationship; premade quizzes are available without teacher-created lessons.

## Authentication

Students and teachers can self-register through `POST /api/users/register` with `firstName`, `lastName`, `email`, `password`, and `role` (`STUDENT` or `TEACHER`). Both names are required. Passwords must be 8-72 characters and are stored as BCrypt hashes. The API normalizes email addresses and initializes reward points to zero.

Log in with `POST /api/users/login` using `email` and `password`. Successful login creates a server-side session and returns the signed-in user's public profile; the session identifier is an HttpOnly, SameSite=Lax cookie. `GET /api/auth/me` returns the current user's profile, and `POST /api/auth/logout` invalidates the session. The frontend keeps the session cookie automatically and sends the CSRF token from `GET /api/auth/csrf` on state-changing requests.

For HTTPS deployments, set `SESSION_COOKIE_SECURE=true` so the session cookie is sent only over secure connections. Authentication is required for API access. Students can use the adaptive math quizzes; teachers can manage quiz, question, and generic attempt records. The remaining workspace resources are shared in this initial release.

To confirm the correct backend is running, `GET http://localhost:8080/api/auth/csrf` should return `200`, and `GET http://localhost:8080/api/auth/me` should return `401` while signed out. A `404` for either route usually means an older/different Spring Boot app is still serving port 8080. Stop that verified process and restart this repository's backend from its root using `.\mvnw.cmd spring-boot:run`. If registration cannot connect to MySQL, confirm the XAMPP MySQL service is running and that `DATABASE_URL`, `DATABASE_USERNAME`, and `DATABASE_PASSWORD` match the configured local database; repository defaults are `localhost:3306/adaptilearn`, `root`, and a blank password.

If startup reports `UnsupportedClassVersionError` (for example, class-file version 69 with a Java 17 runtime), VS Code's Java language server may have compiled `target/classes` using a newer JDK than Maven uses. Set the VS Code project's Java runtime to Java 17 to match `pom.xml`, run **Java: Clean Java Language Server Workspace**, then rebuild and restart the backend so stale class files are replaced.
