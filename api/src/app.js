const express = require('express');
const helmet = require('helmet');
const cors = require('cors');
const rateLimit = require('express-rate-limit');
const pinoHttp = require('pino-http');
const config = require('./config');
const AppError = require('./utils/AppError');

const app = express();

// Security Middleware
app.use(helmet());
app.use(cors({
  origin: config.CORS_ORIGINS === '*' ? '*' : config.CORS_ORIGINS.split(',')
}));

// Body parser
app.use(express.json({ limit: '50kb' }));

// Logging
app.use(pinoHttp({
  level: process.env.NODE_ENV !== 'production' ? 'debug' : 'info'
}));

// Trust proxy - Exact hop count needed (e.g. 1 for Heroku/Render)
app.set('trust proxy', 1);

// Rate Limiting
const limiter = rateLimit({
  windowMs: 15 * 60 * 1000,
  max: 100,
  keyGenerator: (req) => {
    // Decode token if it exists (auth middleware runs after this)
    const authHeader = req.headers.authorization;
    if (authHeader && authHeader.startsWith('Bearer ')) {
      const token = authHeader.substring(7);
      try {
        const decoded = require('jsonwebtoken').decode(token);
        if (decoded && decoded.id) {
          return decoded.id;
        }
      } catch (e) {}
    }
    return req.ip;
  },
  message: 'Too many requests, please try again later.'
});
app.use('/api', limiter);

// Routes
app.use('/health', require('./routes/health'));
app.use('/api/v1/auth', require('./modules/auth/auth.routes'));
app.use('/api/v1/users', require('./modules/users/user.routes'));
app.use('/api/v1/mood', require('./modules/mood/mood.routes'));
app.use('/api/v1/stress', require('./modules/stress/stress.routes'));
app.use('/api/v1/journal', require('./modules/journal/journal.routes'));
app.use('/api/v1/learning-profile', require('./modules/learningProfile/learningProfile.routes'));
app.use('/api/v1/assistant', require('./modules/assistant/assistant.routes'));
app.use('/api/v1/insights', require('./modules/insights/insights.routes'));
app.use('/api/v1/support', require('./modules/support/support.routes'));
app.use('/api/v1/subjects', require('./modules/subjects/subject.routes'));
app.use('/api/v1/tasks', require('./modules/tasks/task.routes'));
app.use('/api/v1/schedules', require('./modules/schedules/schedule.routes'));
app.use('/api/v1/daily-goals', require('./modules/dailyGoals/dailyGoal.routes'));
app.use('/api/v1/pomodoro', require('./modules/pomodoro/pomodoro.routes'));
app.use('/api/v1/quizzes', require('./modules/quizzes/quiz.routes'));
app.use('/api/v1/progress', require('./modules/progress/progress.routes'));
app.use('/api/v1/focus', require('./modules/focus/focus.routes'));
app.use('/api/v1/gamification', require('./modules/gamification/gamification.routes'));

// 404 Handler
app.all('*', (req, res, next) => {
  next(new AppError(`Can't find ${req.originalUrl} on this server!`, 404, 'NOT_FOUND'));
});

// Global Error Handler
app.use((err, req, res, next) => {
  const statusCode = err.statusCode || 500;
  const code = err.code || 'INTERNAL_SERVER_ERROR';
  const message = err.message || 'Something went wrong';

  res.status(statusCode).json({
    error: {
      code,
      message,
      ...(err.details ? { details: err.details } : {})
    }
  });
});

module.exports = app;
