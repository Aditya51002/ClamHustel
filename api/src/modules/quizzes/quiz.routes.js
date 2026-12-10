const express = require('express');
const router = express.Router();
const controller = require('./quiz.controller');
const { generateQuizSchema, submitAttemptSchema } = require('./quiz.schema');
const auth = require('../../middleware/auth');
const validate = require('../../middleware/validate');
const asyncHandler = require('../../utils/asyncHandler');

router.use(auth);

router.post('/generate', validate(generateQuizSchema), asyncHandler(controller.generate));
router.get('/results', asyncHandler(controller.getResults));
router.route('/')
  .get(asyncHandler(controller.getAll));

router.get('/:id', asyncHandler(controller.getById));
router.post('/:id/attempts', validate(submitAttemptSchema), asyncHandler(controller.submitAttempt));

module.exports = router;
