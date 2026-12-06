const axios = require('axios');
const config = require('../../config');
const AppError = require('../../utils/AppError');

const aiClient = axios.create({
  baseURL: config.AI_SERVICE_URL,
  timeout: 30000,
  headers: {
    'X-Service-Key': config.AI_SERVICE_KEY,
    'Content-Type': 'application/json'
  }
});

// Interceptor to map errors
aiClient.interceptors.response.use(
  (response) => response.data,
  (error) => {
    // If it's an Axios error and we didn't get a response, it's a network issue
    const message = error.response?.data?.detail || error.message || 'AI Service Unavailable';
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
