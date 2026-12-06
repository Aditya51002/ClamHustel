jest.mock('axios', () => {
  const client = {
    interceptors: { response: { use: jest.fn() } },
    post: jest.fn()
  };
  return {
    create: jest.fn(() => client),
    __mockClient: client
  };
});

jest.mock('../src/config', () => ({
  AI_SERVICE_URL: 'http://localhost:8000',
  AI_SERVICE_KEY: 'test-service-key',
  AI_TIMEOUT_MS: 70000
}));

const axios = require('axios');
const aiClient = require('../src/modules/ai/aiClient');
const rejectResponse = axios.__mockClient.interceptors.response.use.mock.calls[0][1];

describe('AI client error mapping', () => {
  it('maps AI validation errors to 502 AI_BAD_REQUEST', async () => {
    await expect(rejectResponse({
      response: { status: 422, data: { detail: 'Invalid payload' } },
      config: { url: '/v1/planner/generate' }
    })).rejects.toMatchObject({ statusCode: 502, code: 'AI_BAD_REQUEST' });
  });

  it('maps timeouts to 503 AI_TIMEOUT', async () => {
    await expect(rejectResponse({
      code: 'ECONNABORTED',
      message: 'timeout of 70000ms exceeded',
      config: { url: '/v1/assistant/chat' }
    })).rejects.toMatchObject({ statusCode: 503, code: 'AI_TIMEOUT' });
  });

  it('maps other failures to 503 AI_UNAVAILABLE', async () => {
    await expect(rejectResponse({
      response: { status: 500, data: { detail: 'AI unavailable' } },
      config: { url: '/v1/insights' }
    })).rejects.toMatchObject({ statusCode: 503, code: 'AI_UNAVAILABLE' });
  });
});
