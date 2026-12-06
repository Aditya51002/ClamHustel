const mongoose = require('mongoose');
const deletionRegistry = require('../../utils/deletionRegistry');

const journalEntrySchema = new mongoose.Schema({
  userId: { type: mongoose.Schema.Types.ObjectId, ref: 'User', required: true },
  title: { type: String },
  body: { type: String, required: true },
  mood: { type: String },
  sentiment: { type: Number },
  themes: [{ type: String }],
  crisis: { type: Boolean, default: false }
}, { timestamps: true });

const JournalEntry = mongoose.model('JournalEntry', journalEntrySchema);
deletionRegistry.registerModel(JournalEntry);
module.exports = JournalEntry;
