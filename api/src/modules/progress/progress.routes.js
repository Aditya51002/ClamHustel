const express = require('express');
const router = express.Router();
const controller = require('./progress.controller');
const auth = require('../../middleware/auth');
const asyncHandler = require('../../utils/asyncHandler');

router.use(auth);
router.get('/overview', asyncHandler(controller.getOverview));

module.exports = router;
