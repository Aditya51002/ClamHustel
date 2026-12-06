const mongoose = require('mongoose');
const deletionRegistry = require('../../utils/deletionRegistry');

const insightCacheSchema = new mongoose.Schema({
  userId: { type: mongoose.Schema.Types.ObjectId, ref: 'User', required: true },
  date: { type: String, required: true }, // yyyy-mm-dd
  days: { type: Number, required: true },
  data: { type: mongoose.Schema.Types.Mixed, required: true },
  createdAt: { type: Date, default: Date.now, expires: 86400 } // TTL 24h
});

const InsightCache = mongoose.model('InsightCache', insightCacheSchema);
deletionRegistry.registerModel(InsightCache);
module.exports = InsightCache;
