const mongoose = require('mongoose');
const deletionRegistry = require('../../utils/deletionRegistry');

const distractionAttemptSchema = new mongoose.Schema({
  userId: { type: mongoose.Schema.Types.ObjectId, ref: 'User', required: true },
  sessionId: { type: mongoose.Schema.Types.ObjectId, ref: 'FocusSession', required: true },
  eventId: { type: String, trim: true, maxlength: 128 },
  packageName: { type: String, required: true },
  appLabel: { type: String, required: true },
  at: { type: Date, required: true }
}, { timestamps: true });

distractionAttemptSchema.index(
  { userId: 1, sessionId: 1, eventId: 1 },
  { unique: true, partialFilterExpression: { eventId: { $type: 'string' } } }
);

const DistractionAttempt = mongoose.model('DistractionAttempt', distractionAttemptSchema);
deletionRegistry.registerModel(DistractionAttempt);
module.exports = DistractionAttempt;
