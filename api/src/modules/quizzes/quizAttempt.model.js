const mongoose = require('mongoose');
const deletionRegistry = require('../../utils/deletionRegistry');

const quizAttemptSchema = new mongoose.Schema({
  userId: { type: mongoose.Schema.Types.ObjectId, ref: 'User', required: true },
  quizId: { type: mongoose.Schema.Types.ObjectId, ref: 'Quiz', required: true },
  answers: [{ type: Number, required: true }],
  score: { type: Number, required: true }, // percentage or count
  durationSec: { type: Number, required: true }
}, { timestamps: true });

const QuizAttempt = mongoose.model('QuizAttempt', quizAttemptSchema);
deletionRegistry.registerModel(QuizAttempt);
module.exports = QuizAttempt;
