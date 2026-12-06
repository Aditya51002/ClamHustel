const quizService = require('./quiz.service');
const AppError = require('../../utils/AppError');

exports.generate = async (req, res) => {
  const quiz = await quizService.generateQuiz(req.user.id, req.body);
  res.status(201).json(quiz);
};

exports.getAll = async (req, res) => {
  const quizzes = await quizService.getAllQuizzes(req.user.id, req.query.subjectId);
  res.json({ quizzes });
};

exports.getById = async (req, res) => {
  const quiz = await quizService.getQuizById(req.params.id, req.user.id);
  if (!quiz) throw new AppError('Quiz not found', 404, 'NOT_FOUND');
  res.json(quiz);
};

exports.submitAttempt = async (req, res) => {
  const result = await quizService.submitAttempt(req.params.id, req.user.id, req.body.answers, req.body.durationSec);
  res.status(201).json(result);
};

exports.getResults = async (req, res) => {
  const results = await quizService.getResults(req.user.id, req.query.subjectId);
  res.json(results);
};
