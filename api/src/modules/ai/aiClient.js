const axios = require('axios');
const pino = require('pino');
const config = require('../../config');
const AppError = require('../../utils/AppError');

const logger = pino({ name: 'aiClient' });
const aiClient = axios.create({
  baseURL: config.AI_SERVICE_URL,
  timeout: config.AI_TIMEOUT_MS,
  headers: {
    'X-Service-Key': config.AI_SERVICE_KEY,
    'Content-Type': 'application/json'
  }
});

// Interceptor to map errors
aiClient.interceptors.response.use(
  (response) => response.data,
  (error) => {
    const status = error.response?.status;
    const url = error.config?.url;
    const detail = error.response?.data?.detail || error.message || 'AI Service Unavailable';
    logger.error({ status, url, detail }, 'AI service request failed');

    const message = typeof detail === 'string' ? detail : JSON.stringify(detail);
    if (status === 422) {
      return Promise.reject(new AppError(message, 502, 'AI_BAD_REQUEST'));
    }
    if (error.code === 'ECONNABORTED' || error.code === 'ETIMEDOUT') {
      return Promise.reject(new AppError(message, 503, 'AI_TIMEOUT'));
    }
    return Promise.reject(new AppError(message, 503, 'AI_UNAVAILABLE'));
  }
);

exports.chat = async (message, history, profile) => {
  return await aiClient.post('/v1/assistant/chat', { message, history, profile });
};

exports.generatePlanner = async (data) => {
  return await aiClient.post('/v1/planner/generate', data);
};

exports.generateQuiz = async (data) => {
  return await aiClient.post('/v1/quiz/generate', data);
};

exports.getInsights = async (data) => {
  return await aiClient.post('/v1/insights', data);
};

exports.analyzeJournal = async (text) => {
  return await aiClient.post('/v1/journal/analyze', { text });
};
