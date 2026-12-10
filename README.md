# Interview Prime

A technical interview practice app with a Spring Boot backend and a static HTML frontend.

## Run locally

1. Use Java 17 or 21 and Maven. Allow your current IP in MongoDB Atlas and ensure your database user can access `interviewprime`.
2. Copy `GetGoalBackend/.env.example` to `GetGoalBackend/.env` and fill in your Gemini API key and Atlas URI. `.env` is ignored by Git. Encode reserved characters in URI credentials as described in [MongoDB's connection guide](https://www.mongodb.com/docs/atlas/driver-connection/).
3. Start the backend and frontend together:

   ```sh
   cd GetGoalBackend
   mvn spring-boot:run
   ```

4. Open http://localhost:8080. Requests use the same origin. For frontend development only, port 8765 remains supported if opened using the same localhost hostname as the backend. Existing shell environment variables take precedence over `.env`.

## Deploy to Render

1. Push this repository to GitHub **without** the local `.env` file. `render.yaml` describes a single Docker web service that serves both the Java app and frontend.
2. In Render, create a Blueprint from the repository and choose the desired branch. Enter `GEMINI_API_KEY` and `MONGODB_URI` as Render environment variables when prompted. Never put their values in Git or `render.yaml`.
3. Add the Render service's outbound IP ranges to the MongoDB Atlas project's IP access list; see [Render outbound IPs](https://render.com/docs/outbound-ip-addresses). The database remains `interviewprime`.
4. Wait for the build and verify signup, login, and an interview question on the Render HTTPS URL.

The free web service is suitable for a demo: it sleeps after inactivity and may restart, which clears active login sessions and in-memory rate limits. Render's free tier is not recommended for production; see [free service limits](https://render.com/docs/free). For public production use, add durable shared rate limiting, email verification, account recovery, monitoring, and appropriate privacy and data-retention controls. The built-in per-instance request limits provide only basic abuse protection.

The default model is `gemini-3.5-flash-lite`, which Google lists on its free tier. Free-tier availability and quotas depend on the Google project; paid-tier billing follows the project's billing configuration. To use another model, set `GEMINI_MODEL` before starting the backend. See [Gemini pricing](https://ai.google.dev/gemini-api/docs/pricing) and [rate limits](https://ai.google.dev/gemini-api/docs/rate-limits).

The app uses your browser's speech recognition and speech synthesis for voice. Gemini receives the interview prompts and answer transcripts; Google's free-tier terms allow it to use content to improve its products. Avoid sensitive personal information during testing.
