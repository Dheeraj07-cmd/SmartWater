import React, { useEffect, useRef, useState } from 'react';
import { clearAiChatHistory, sendAiChatMessage } from '../services/gatewayFeaturesApi';

const QUICK_PROMPTS = [
  'What was my last water bill and due date?',
  'How much water did I use this week and how can I save more?',
  'Do I have any active leak alerts?',
  'My water meter display is blank, please report a meter fault ticket.',
];

const INITIAL_MESSAGE = {
  role: 'assistant',
  text: 'Hi! I am SmartWater AI. Ask me about your water usage, latest invoices, leak alerts, conservation tips, or ask me to open a support ticket for you.',
  model: null,
  fallback: false,
  timestamp: new Date().toISOString(),
};

export default function AiAssistantWidget({ isResident = true }) {
  const [open, setOpen] = useState(false);
  const [messages, setMessages] = useState([INITIAL_MESSAGE]);
  const [input, setInput] = useState('');
  const [loading, setLoading] = useState(false);
  const [clearing, setClearing] = useState(false);
  const bottomRef = useRef(null);

  useEffect(() => {
    if (open) {
      bottomRef.current?.scrollIntoView({ behavior: 'smooth' });
    }
  }, [messages, open, loading]);

  if (!isResident) return null;

  const handleSend = async (textToSend) => {
    const trimmed = (textToSend ?? input).trim();
    if (!trimmed || loading) return;

    setInput('');
    setMessages((prev) => [
      ...prev,
      { role: 'user', text: trimmed, timestamp: new Date().toISOString() },
    ]);
    setLoading(true);

    try {
      const res = await sendAiChatMessage(trimmed);
      setMessages((prev) => [
        ...prev,
        {
          role: 'assistant',
          text: res.reply,
          model: res.model,
          fallback: Boolean(res.fallback),
          timestamp: res.timestamp || new Date().toISOString(),
        },
      ]);
    } catch (err) {
      setMessages((prev) => [
        ...prev,
        {
          role: 'assistant',
          text:
            err.friendlyMessage ||
            'Could not reach SmartWater AI right now. Please try again or use the Support Helpdesk.',
          model: 'error',
          fallback: true,
          timestamp: new Date().toISOString(),
        },
      ]);
    } finally {
      setLoading(false);
    }
  };

  const handleClear = async () => {
    if (clearing || loading) return;
    setClearing(true);
    try {
      await clearAiChatHistory();
      setMessages([
        {
          ...INITIAL_MESSAGE,
          text: 'Conversation memory cleared. How can I help you with your water account?',
          timestamp: new Date().toISOString(),
        },
      ]);
    } catch (err) {
      console.error('Failed to clear chat history:', err);
    } finally {
      setClearing(false);
    }
  };

  return (
    <div style={{ position: 'fixed', bottom: 24, right: 24, zIndex: 1000, fontFamily: 'system-ui, sans-serif' }}>
      {open && (
        <div
          style={{
            width: 390,
            maxWidth: 'calc(100vw - 32px)',
            height: 540,
            maxHeight: 'calc(100vh - 110px)',
            background: '#ffffff',
            borderRadius: 16,
            boxShadow: '0 16px 40px rgba(15, 23, 42, 0.22)',
            border: '1px solid #e2e8f0',
            display: 'flex',
            flexDirection: 'column',
            overflow: 'hidden',
            marginBottom: 12,
          }}
        >
          {/* Header */}
          <div
            style={{
              background: 'linear-gradient(135deg, #0284c7, #1d4ed8)',
              color: '#ffffff',
              padding: '14px 16px',
              display: 'flex',
              alignItems: 'center',
              justifyContent: 'space-between',
            }}
          >
            <div>
              <div style={{ fontWeight: 700, fontSize: 15 }}>SmartWater AI Assistant</div>
              <div style={{ fontSize: 11, opacity: 0.9 }}>Live Bills, Usage, Leaks & Auto-Tickets</div>
            </div>
            <div style={{ display: 'flex', gap: 8 }}>
              <button
                type="button"
                onClick={handleClear}
                disabled={clearing}
                title="Clear conversation memory"
                style={{
                  background: 'rgba(255,255,255,0.18)',
                  color: '#fff',
                  border: 'none',
                  borderRadius: 6,
                  padding: '5px 8px',
                  fontSize: 12,
                  cursor: 'pointer',
                }}
              >
                {clearing ? '...' : 'Clear'}
              </button>
              <button
                type="button"
                onClick={() => setOpen(false)}
                aria-label="Close AI Assistant"
                style={{
                  background: 'rgba(255,255,255,0.18)',
                  color: '#fff',
                  border: 'none',
                  borderRadius: 6,
                  padding: '5px 9px',
                  fontSize: 13,
                  cursor: 'pointer',
                }}
              >
                ✕
              </button>
            </div>
          </div>

          {/* Messages */}
          <div
            style={{
              flex: 1,
              overflowY: 'auto',
              padding: 14,
              background: '#f8fafc',
              display: 'flex',
              flexDirection: 'column',
              gap: 10,
            }}
          >
            {messages.map((m, idx) => {
              const isUser = m.role === 'user';
              return (
                <div
                  key={idx}
                  style={{
                    alignSelf: isUser ? 'flex-end' : 'flex-start',
                    maxWidth: '86%',
                    background: isUser ? '#1d4ed8' : m.fallback ? '#fffbeb' : '#ffffff',
                    color: isUser ? '#ffffff' : '#0f172a',
                    border: isUser ? 'none' : m.fallback ? '1px solid #f59e0b' : '1px solid #e2e8f0',
                    borderRadius: isUser ? '14px 14px 4px 14px' : '14px 14px 14px 4px',
                    padding: '10px 12px',
                    fontSize: 13.5,
                    lineHeight: 1.5,
                    whiteSpace: 'pre-wrap',
                    wordBreak: 'break-word',
                  }}
                >
                  <div>{m.text}</div>
                  {!isUser && m.model && (
                    <div
                      style={{
                        marginTop: 6,
                        fontSize: 10.5,
                        color: m.fallback ? '#b45309' : '#64748b',
                      }}
                    >
                      {m.fallback ? 'Fallback response' : `Model: ${m.model}`}
                    </div>
                  )}
                </div>
              );
            })}

            {loading && (
              <div
                style={{
                  alignSelf: 'flex-start',
                  background: '#ffffff',
                  border: '1px solid #e2e8f0',
                  borderRadius: 12,
                  padding: '8px 12px',
                  fontSize: 13,
                  color: '#475569',
                }}
              >
                Checking your live water data and thinking...
              </div>
            )}
            <div ref={bottomRef} />
          </div>

          {/* Quick Prompt Chips */}
          {messages.length <= 2 && !loading && (
            <div
              style={{
                padding: '8px 12px',
                background: '#f1f5f9',
                borderTop: '1px solid #e2e8f0',
                display: 'flex',
                flexWrap: 'wrap',
                gap: 6,
              }}
            >
              {QUICK_PROMPTS.map((q) => (
                <button
                  key={q}
                  type="button"
                  onClick={() => handleSend(q)}
                  style={{
                    fontSize: 11.5,
                    background: '#ffffff',
                    color: '#0369a1',
                    border: '1px solid #bae6fd',
                    borderRadius: 999,
                    padding: '4px 10px',
                    cursor: 'pointer',
                    textAlign: 'left',
                  }}
                >
                  {q}
                </button>
              ))}
            </div>
          )}

          {/* Input Form */}
          <form
            onSubmit={(e) => {
              e.preventDefault();
              handleSend();
            }}
            style={{
              display: 'flex',
              gap: 8,
              padding: 10,
              borderTop: '1px solid #e2e8f0',
              background: '#ffffff',
            }}
          >
            <input
              type="text"
              value={input}
              onChange={(e) => setInput(e.target.value)}
              placeholder="Ask about bills, usage, leaks, or report an issue..."
              maxLength={1000}
              disabled={loading}
              style={{
                flex: 1,
                padding: '9px 12px',
                borderRadius: 8,
                border: '1px solid #cbd5e1',
                fontSize: 13.5,
                outline: 'none',
              }}
            />
            <button
              type="submit"
              disabled={loading || !input.trim()}
              style={{
                background: loading || !input.trim() ? '#94a3b8' : '#0284c7',
                color: '#ffffff',
                border: 'none',
                borderRadius: 8,
                padding: '0 14px',
                fontWeight: 600,
                fontSize: 13.5,
                cursor: loading || !input.trim() ? 'not-allowed' : 'pointer',
              }}
            >
              Send
            </button>
          </form>
        </div>
      )}

      {/* Floating Toggle Button */}
      <button
        type="button"
        onClick={() => setOpen((v) => !v)}
        style={{
          background: 'linear-gradient(135deg, #0284c7, #1d4ed8)',
          color: '#ffffff',
          border: 'none',
          borderRadius: 999,
          padding: '12px 18px',
          fontWeight: 600,
          fontSize: 14,
          boxShadow: '0 8px 24px rgba(2, 132, 199, 0.35)',
          cursor: 'pointer',
          display: 'flex',
          alignItems: 'center',
          gap: 8,
          marginLeft: 'auto',
        }}
      >
        <span>{open ? 'Close AI' : 'Ask SmartWater AI'}</span>
      </button>
    </div>
  );
}