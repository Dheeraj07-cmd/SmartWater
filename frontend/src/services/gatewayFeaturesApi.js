import api from '../api/axios';

/**
 * Phase 4: Blacklist the current JWT in Redis on logout so old tokens are rejected immediately at Gateway.
 */
export async function logoutFromServer() {
  try {
    if (localStorage.getItem('jwt_token')) {
      await api.post('/auth/logout');
    }
  } catch (err) {
    console.warn('Server logout warning:', err.friendlyMessage || err.message);
  } finally {
    localStorage.clear();
  }
}

/**
 * Phase 5: Send a prompt to SmartWater Spring AI + Groq chatbot (live RAG + @Tool ticket creation).
 */
export async function sendAiChatMessage(message) {
  const { data } = await api.post('/resident/support/chat', { message });
  return data.data; // { reply, model, fallback, timestamp }
}

/**
 * Phase 5: Clear rolling conversation history for the logged-in resident.
 */
export async function clearAiChatHistory() {
  const { data } = await api.delete('/resident/support/chat/history');
  return data;
}