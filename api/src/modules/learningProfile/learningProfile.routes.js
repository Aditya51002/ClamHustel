const express = require('express');
const router = express.Router();
const controller = require('./learningProfile.controller');
const { updateProfileSchema } = require('./learningProfile.schema');
const auth = require('../../middleware/auth');
const validate = require('../../middleware/validate');
const asyncHandler = require('../../utils/asyncHandler');

router.use(auth);

router.get('/questions', asyncHandler(controller.getQuestions));
router.route('/')
  .get(asyncHandler(controller.getProfile))
  .put(validate(updateProfileSchema), asyncHandler(controller.updateProfile));

module.exports = router;
