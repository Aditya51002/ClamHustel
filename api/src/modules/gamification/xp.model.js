const mongoose = require('mongoose');
const deletionRegistry = require('../../utils/deletionRegistry');

const xpLedgerSchema = new mongoose.Schema({
  userId: { type: mongoose.Schema.Types.ObjectId, ref: 'User', required: true },
  eventType: { type: String, required: true },
  sourceId: { type: String, required: true },
  amount: { type: Number, required: true },
  category: {
    type: String,
    enum: ['academic', 'wellbeing', 'general'],
    default: 'general'
  },
  eventId: { type: String },
  description: { type: String },
  createdAt: { type: Date, default: Date.now }
});

xpLedgerSchema.index({ userId: 1, eventType: 1, sourceId: 1 }, { unique: true });
xpLedgerSchema.index({ userId: 1, createdAt: -1 });

const XpLedger = mongoose.model('XpLedger', xpLedgerSchema);
deletionRegistry.registerModel(XpLedger);
module.exports = XpLedger;
