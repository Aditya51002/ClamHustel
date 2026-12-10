const express = require('express');
const router = express.Router();
const controller = require('./stress.controller');
const { createAssessmentSchema } = require('./stress.schema');
const auth = require('../../middleware/auth');
const validate = require('../../middleware/validate');
const asyncHandler = require('../../utils/asyncHandler');

router.use(auth);

router.get('/assessment', asyncHandler(controller.getAssessment));
router.post('/assessment', validate(createAssessmentSchema), asyncHandler(controller.submitAssessment));

module.exports = router;
