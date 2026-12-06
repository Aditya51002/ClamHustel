const express = require('express');
const router = express.Router();
const controller = require('./assistant.controller');
const { chatSchema } = require('./assistant.schema');
const auth = require('../../middleware/auth');
const validate = require('../../middleware/validate');
const asyncHandler = require('../../utils/asyncHandler');
const rateLimit = require('express-rate-limit');
const config = require('../../config');

const chatLimiter = rateLimit({
  windowMs: config.CHAT_RATE_LIMIT_WINDOW_MS,
  max: config.CHAT_RATE_LIMIT_MAX,
  message: { error: { code: 'TOO_MANY_REQUESTS', message: 'Too many messages, please wait.' } }
});

router.use(auth);

router.post('/chat', chatLimiter, validate(chatSchema), asyncHandler(controller.chat));

module.exports = router;
