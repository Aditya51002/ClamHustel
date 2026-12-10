const express = require('express');
const router = express.Router();
const authController = require('./auth.controller');
const { registerSchema, loginSchema, refreshSchema, logoutSchema } = require('./auth.schema');
const validate = require('../../middleware/validate');
const asyncHandler = require('../../utils/asyncHandler');
const rateLimit = require('express-rate-limit');

const authLimiter = rateLimit({
  windowMs: 15 * 60 * 1000,
  max: process.env.NODE_ENV === "test" ? 100 : 10,
  keyGenerator: (req) => req.ip,
  message: 'Too many auth requests from this IP, please try again later.'
});

router.post('/register', authLimiter, validate(registerSchema), asyncHandler(authController.register));
router.post('/login', authLimiter, validate(loginSchema), asyncHandler(authController.login));
router.post('/refresh', validate(refreshSchema), asyncHandler(authController.refresh));
router.post('/logout', validate(logoutSchema), asyncHandler(authController.logout));

module.exports = router;
