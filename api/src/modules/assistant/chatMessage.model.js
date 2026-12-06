const mongoose = require('mongoose');
const deletionRegistry = require('../../utils/deletionRegistry');

const chatMessageSchema = new mongoose.Schema({
  userId: { type: mongoose.Schema.Types.ObjectId, ref: 'User', required: true },
  role: { type: String, enum: ['user', 'model'], required: true },
  content: { type: String, required: true },
  createdAt: { type: Date, default: Date.now }
});

const ChatMessage = mongoose.model('ChatMessage', chatMessageSchema);
deletionRegistry.registerModel(ChatMessage);
module.exports = ChatMessage;
