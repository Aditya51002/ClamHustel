const stressService = require('../../src/modules/stress/stress.service');

describe('Stress Service', () => {
  it('should score assessment properly and apply reverse scoring', () => {
    // 10 answers, 0-4
    // Reverse scored indices: 3, 4, 6, 7
    // Items: 0,1,2,3,4,5,6,7,8,9
    const answers = [0, 0, 0, 4, 4, 0, 4, 4, 0, 0]; 
    // reverse of 4 is (4-4)=0. So all effectively 0.
    const result = stressService.scoreAssessment(answers);
    expect(result.score).toBe(0);
    expect(result.band).toBe('low');
    
    const all4s = [4, 4, 4, 0, 0, 4, 0, 0, 4, 4];
    // reverse of 0 is 4. So all effectively 4. Total = 40.
    const resultMax = stressService.scoreAssessment(all4s);
    expect(resultMax.score).toBe(40);
    expect(resultMax.band).toBe('high');
  });
});
