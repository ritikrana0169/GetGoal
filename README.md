# Interview Prime (GetGoal)

Interview Prime is an AI-assisted technical interview practice app. Students choose a role, skills, and experience level, answer questions using browser speech input, and get feedback on their answers. A Java backend serves the frontend, stores student profiles in MongoDB, and uses Gemini for interview questions and feedback.

**Live app:** https://interview-prime.onrender.com/ — sign up or log in to try an interview. The free Render service may take a short time to wake up.

## Features

- Role-based interview questions tailored to skills and experience level
- Spoken questions and voice answers through browser speech APIs
- AI feedback for each answer
- Student registration and login
- Password hashing, CSRF protection, and basic request rate limits

## Tech stack

| Layer | Tools |
| --- | --- |
| Backend | Java, Spring Boot, Spring Security, Maven |
| Database | MongoDB Atlas, Spring Data MongoDB |
| AI | Gemini API |
| Frontend | HTML, CSS, JavaScript, Web Speech API |
| Deployment | Docker, Render |

## Run locally

1. Install Java 17 or 21 and Maven. Allow your IP address in MongoDB Atlas.
2. Copy GetGoalBackend/.env.example to GetGoalBackend/.env. Set GEMINI_API_KEY and MONGODB_URI there. Never commit this file.
3. From GetGoalBackend, run: mvn spring-boot:run
4. Open http://localhost:8080. The Spring Boot app serves the frontend and API on the same origin.

## Deploy

The repository includes Dockerfile and render.yaml for a single Render web service. Set GEMINI_API_KEY and MONGODB_URI in Render environment variables, and allow Render outbound IPs in MongoDB Atlas. The free service can sleep after inactivity and may clear active sessions when it restarts.

Browser speech support varies by browser. Interview prompts and answer transcripts are sent to Gemini, so avoid entering sensitive personal information in the demo.
