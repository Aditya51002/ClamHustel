const StressAssessment = require('./stress.model');
const pss10Data = require('../../data/pss10.json');

exports.getAssessmentItems = () => {
  return pss10Data.items;
};

exports.scoreAssessment = (answers) => {
  let score = 0;
  answers.forEach((ans, index) => {
    if (pss10Data.reverseScoredIndexes.includes(index)) {
      score += (4 - ans);
    } else {
      score += ans;
    }
  });
  
  let band = 'moderate';
  for (const [key, range] of Object.entries(pss10Data.bands)) {
    if (score >= range.min && score <= range.max) {
      band = key;
      break;
    }
  }
  
  return { score, band };
};

exports.saveAssessment = async (userId, answers) => {
  const { score, band } = exports.scoreAssessment(answers);
  return await StressAssessment.create({ userId, answers, score, band });
};
