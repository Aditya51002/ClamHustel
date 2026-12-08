const Quiz = require('./quiz.model');
const QuizAttempt = require('./quizAttempt.model');
const Subject = require('../subjects/subject.model');
const aiClient = require('../ai/aiClient');
const eventBus = require('../../events/bus');
const eventTypes = require('../../events/types');
const AppError = require('../../utils/AppError');

exports.generateQuiz = async (userId, data) => {
  const aiRes = await aiClient.generateQuiz({
    subjectName: data.subjectName,
    topic: data.topic,
    difficulty: data.difficulty,
    count: data.count
  });

  const quiz = await Quiz.create({
    userId,
    subjectId: data.subjectId,
    topic: data.topic,
    difficulty: data.difficulty,
    questions: aiRes.questions
  });

  return exports.sanitizeQuiz(quiz);
};

exports.sanitizeQuiz = (quiz) => {
  const obj = quiz.toObject ? quiz.toObject() : quiz;
  obj.questions = obj.questions.map(q => {
    const { correctIndex, ...rest } = q;
    return rest; // never expose correctIndex on general GET
  });
  return obj;
};

exports.getAllQuizzes = async (userId, subjectId) => {
  const query = { userId };
  if (subjectId) query.subjectId = subjectId;
  const quizzes = await Quiz.find(query).sort({ createdAt: -1 });
  return quizzes.map(q => exports.sanitizeQuiz(q));
};

exports.getQuizById = async (id, userId) => {
  const quiz = await Quiz.findOne({ _id: id, userId });
  if (!quiz) return null;
  return exports.sanitizeQuiz(quiz);
};

exports.submitAttempt = async (quizId, userId, answers, durationSec) => {
  const quiz = await Quiz.findOne({ _id: quizId, userId });
  if (!quiz) throw new AppError('Quiz not found', 404, 'NOT_FOUND');

  let correctCount = 0;
  quiz.questions.forEach((q, idx) => {
    if (answers[idx] === q.correctIndex) {
      correctCount++;
    }
  });

  const score = Math.round((correctCount / quiz.questions.length) * 100);

  const attempt = await QuizAttempt.create({
    userId,
    quizId,
    answers,
    score,
    durationSec
  });

  eventBus.emit(eventTypes.QUIZ_SUBMITTED, { userId, quizId, attemptId: String(attempt._id), score, correctCount });

  return {
    score,
    correctCount,
    total: quiz.questions.length,
    attemptId: attempt._id,
    questionsWithExplanations: quiz.questions.map(q => ({
      text: q.text,
      options: q.options,
      correctIndex: q.correctIndex,
      explanation: q.explanation
    }))
  };
};

exports.getResults = async (userId, subjectId) => {
  const query = { userId };
  if (subjectId) {
    const quizzes = await Quiz.find({ userId, subjectId }).select('_id');
    const quizIds = quizzes.map(q => q._id);
    query.quizId = { $in: quizIds };
  }

  const attempts = await QuizAttempt.find(query).sort({ createdAt: -1 }).populate('quizId');
  
  const totalScore = attempts.reduce((acc, a) => acc + a.score, 0);
  const averageScore = attempts.length > 0 ? Math.round(totalScore / attempts.length) : 0;

  return {
    averageScore,
    totalAttempts: attempts.length,
    attempts
  };
};
