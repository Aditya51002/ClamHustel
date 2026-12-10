const mongoose = require('mongoose');
const deletionRegistry = require('../../utils/deletionRegistry');

const gamificationEventSchema = new mongoose.Schema({
  eventId: { type: String, required: true, unique: true },
  userId: { type: mongoose.Schema.Types.ObjectId, ref: 'User', required: true },
  eventType: { type: String, required: true },
  sourceId: { type: String, required: true },
  payload: { type: mongoose.Schema.Types.Mixed, default: {} },
  status: {
    type: String,
    enum: ['PENDING', 'PROCESSING', 'COMPLETED', 'FAILED'],
    default: 'PENDING'
  },
  attempts: { type: Number, default: 0 },
  maxAttempts: { type: Number, default: 5 },
  lastError: { type: String, default: null },
  processedAt: { type: Date, default: null },
  createdAt: { type: Date, default: Date.now }
});

gamificationEventSchema.index({ status: 1, attempts: 1, createdAt: 1 });
gamificationEventSchema.index({ userId: 1, createdAt: -1 });

const GamificationEvent = mongoose.model('GamificationEvent', gamificationEventSchema);
deletionRegistry.registerModel(GamificationEvent);
module.exports = GamificationEvent;
