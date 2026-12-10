const express = require('express');
const router = express.Router();
const controller = require('./gamification.controller');
const auth = require('../../middleware/auth');
const asyncHandler = require('../../utils/asyncHandler');

router.use(auth);

router.get('/profile', asyncHandler(controller.getProfile));
router.get('/history', asyncHandler(controller.getHistory));
router.get('/achievements', asyncHandler(controller.getAchievements));
router.get('/quests', asyncHandler(controller.getQuests));
router.get('/streaks', asyncHandler(controller.getStreaks));
router.get('/unlocks', asyncHandler(controller.getUnlocks));

module.exports = router;
