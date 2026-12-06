const mongoose = require('mongoose');
// Not tied to a user, so no deletionRegistry needed

const supportResourceSchema = new mongoose.Schema({
  country: { type: String, required: true, uppercase: true },
  name: { type: String, required: true },
  phone: { type: String },
  url: { type: String },
  hours: { type: String },
  type: { type: String, enum: ['helpline', 'campus', 'clinic'], required: true }
});

module.exports = mongoose.model('SupportResource', supportResourceSchema);
