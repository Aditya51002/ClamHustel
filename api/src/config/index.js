require('dotenv').config();
const { z } = require('zod');

const envSchema = z.object({
  PORT: z.string().default('3000'),
  MONGO_URI: z.string().url(),
  JWT_ACCESS_SECRET: z.string().min(10),
  JWT_REFRESH_SECRET: z.string().min(10),
  JWT_ACCESS_TTL: z.string().default('15m'),
  JWT_REFRESH_TTL: z.string().default('7d'),
  AI_SERVICE_URL: z.string().url(),
  AI_SERVICE_KEY: z.string().min(10),
  AI_TIMEOUT_MS: z.string().transform(Number).default('70000'),
  CORS_ORIGINS: z.string().default('*'),
  PASSWORD_MIN_LENGTH: z.string().transform(Number).default('8'),
  LOGIN_MAX_FAILED_ATTEMPTS: z.string().transform(Number).default('5'),
  LOGIN_LOCK_MINUTES: z.string().transform(Number).default('15'),
  MOOD_TAGS: z.string().default('Happy,Sad,Stressed,Relaxed,Focused,Tired,Anxious,Excited').transform(s => s.split(',')),
  CHAT_HISTORY_LIMIT: z.string().transform(Number).default('10'),
  CHAT_RATE_LIMIT_WINDOW_MS: z.string().transform(Number).default('60000'),
  CHAT_RATE_LIMIT_MAX: z.string().transform(Number).default('10'),
  OVERPASS_API_URL: z.string().url().default('https://overpass-api.de/api/interpreter'),
  BCRYPT_SALT_ROUNDS: z.string().transform(Number).default('10'),
  SUPPORT_CACHE_TTL_MS: z.string().transform(Number).default('86400000'),
  STUDY_SESSION_MISS_GRACE_MINUTES: z.string().transform(Number).default('60'),
});

const _env = envSchema.safeParse(process.env);

if (!_env.success) {
  console.error('Invalid environment variables:');
  console.error(_env.error.format());
  process.exit(1);
}

module.exports = _env.data;
