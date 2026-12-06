const express = require('express');
const router = express.Router();
const authController = require('./auth.controller');
const { registerSchema, loginSchema, refreshSchema, logoutSchema } = require('./auth.schema');
const validate = require('../../middleware/validate');
const asyncHandler = require('../../utils/asyncHandler');

router.post('/register', validate(registerSchema), asyncHandler(authController.register));
router.post('/login', validate(loginSchema), asyncHandler(authController.login));
router.post('/refresh', validate(refreshSchema), asyncHandler(authController.refresh));
router.post('/logout', validate(logoutSchema), asyncHandler(authController.logout));

module.exports = router;
