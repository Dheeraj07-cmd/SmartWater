import { useEffect, useRef, useState } from 'react';
import { motion, AnimatePresence } from 'framer-motion';
import { Bot, Send, Sparkles, Trash2, X, AlertTriangle } from 'lucide-react';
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
    <div className="fixed bottom-6 right-6 z-50 font-sans">
      <AnimatePresence>
        {open && (
          <motion.div
            initial={{ opacity: 0, y: 20, scale: 0.95 }}
            animate={{ opacity: 1, y: 0, scale: 1 }}
            exit={{ opacity: 0, y: 16, scale: 0.95 }}
            transition={{ duration: 0.2 }}
            className="w-[390px] max-w-[calc(100vw-2rem)] h-[540px] max-h-[calc(100vh-7rem)] mb-3 rounded-2xl overflow-hidden flex flex-col bg-white/95 dark:bg-gray-900/95 backdrop-blur-xl border border-gray-200 dark:border-gray-700 shadow-2xl transition-colors"
          >
            {/* Header */}
            <div className="bg-gradient-to-r from-blue-600 to-cyan-500 dark:from-blue-700 dark:to-cyan-700 text-white px-4 py-3.5 flex items-center justify-between shrink-0">
              <div className="flex items-center gap-2.5">
                <div className="p-2 rounded-xl bg-white/20 backdrop-blur-sm">
                  <Bot size={18} />
                </div>
                <div>
                  <div className="font-bold text-sm leading-tight">SmartWater AI Assistant</div>
                  <div className="text-[11px] text-blue-100">Live Bills, Usage, Leaks & Auto-Tickets</div>
                </div>
              </div>
              <div className="flex items-center gap-1.5">
                <button
                  type="button"
                  onClick={handleClear}
                  disabled={clearing}
                  title="Clear conversation memory"
                  className="p-1.5 rounded-lg bg-white/15 hover:bg-white/25 transition-colors cursor-pointer disabled:opacity-50"
                >
                  <Trash2 size={15} />
                </button>
                <button
                  type="button"
                  onClick={() => setOpen(false)}
                  aria-label="Close AI Assistant"
                  className="p-1.5 rounded-lg bg-white/15 hover:bg-white/25 transition-colors cursor-pointer"
                >
                  <X size={16} />
                </button>
              </div>
            </div>

            {/* Messages */}
            <div className="flex-1 overflow-y-auto p-3.5 bg-slate-50/90 dark:bg-gray-950/70 flex flex-col gap-2.5 transition-colors">
              {messages.map((m, idx) => {
                const isUser = m.role === 'user';
                return (
                  <div
                    key={idx}
                    className={`max-w-[86%] px-3.5 py-2.5 text-[13.5px] leading-relaxed whitespace-pre-wrap break-words shadow-sm ${
                      isUser
                        ? 'self-end bg-gradient-to-r from-blue-600 to-blue-700 text-white rounded-2xl rounded-br-sm'
                        : m.fallback
                          ? 'self-start bg-amber-50 dark:bg-amber-950/60 text-amber-950 dark:text-amber-200 border border-amber-300 dark:border-amber-700 rounded-2xl rounded-bl-sm'
                          : 'self-start bg-white dark:bg-gray-800 text-gray-900 dark:text-gray-100 border border-gray-200 dark:border-gray-700 rounded-2xl rounded-bl-sm'
                    }`}
                  >
                    <div>{m.text}</div>
                    {!isUser && m.model && (
                      <div
                        className={`mt-1.5 text-[10.5px] flex items-center gap-1 ${ m.fallback ? 'text-amber-700 dark:text-amber-400' : 'text-gray-400 dark:text-gray-500' }`} > {m.fallback && <AlertTriangle size={11} />} <span>{m.fallback ? 'Fallback response' : `Model: ${m.model}`}</span>
                      </div>
                    )}
                  </div>
                );
              })}

              {loading && (
                <div className="self-start bg-white dark:bg-gray-800 border border-gray-200 dark:border-gray-700 rounded-2xl rounded-bl-sm px-3.5 py-2.5 text-xs font-medium text-gray-500 dark:text-gray-400 animate-pulse">
                  Checking your live water data and thinking...
                </div>
              )}
              <div ref={bottomRef} />
            </div>

            {/* Quick Prompt Chips */}
            {messages.length <= 2 && !loading && (
              <div className="px-3 py-2.5 bg-slate-100/90 dark:bg-gray-900 border-t border-gray-200 dark:border-gray-800 flex flex-wrap gap-1.5 shrink-0">
                {QUICK_PROMPTS.map((q) => (
                  <button
                    key={q}
                    type="button"
                    onClick={() => handleSend(q)}
                    className="text-[11.5px] text-left px-2.5 py-1 rounded-full bg-white dark:bg-gray-800 text-blue-700 dark:text-cyan-300 border border-blue-200 dark:border-gray-700 hover:bg-blue-50 dark:hover:bg-gray-700 transition-colors cursor-pointer"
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
              className="flex items-center gap-2 p-2.5 border-t border-gray-200 dark:border-gray-800 bg-white dark:bg-gray-900 shrink-0"
            >
              <input
                type="text"
                value={input}
                onChange={(e) => setInput(e.target.value)}
                placeholder="Ask about bills, usage, leaks, or report an issue..."
                maxLength={1000}
                disabled={loading}
                className="flex-1 px-3 py-2 rounded-xl border border-gray-200 dark:border-gray-700 bg-gray-50 dark:bg-gray-800 text-gray-900 dark:text-gray-100 placeholder-gray-400 dark:placeholder-gray-500 text-sm outline-none focus:ring-2 focus:ring-blue-500 transition-colors"
              />
              <button
                type="submit"
                disabled={loading || !input.trim()}
                className="p-2.5 rounded-xl bg-blue-600 hover:bg-blue-700 disabled:bg-gray-300 dark:disabled:bg-gray-700 text-white transition-colors cursor-pointer disabled:cursor-not-allowed shrink-0"
                aria-label="Send message"
              >
                <Send size={16} />
              </button>
            </form>
          </motion.div>
        )}
      </AnimatePresence>

      {/* Floating Toggle Button */}
      <motion.button
        whileHover={{ scale: 1.04 }}
        whileTap={{ scale: 0.96 }}
        type="button"
        onClick={() => setOpen((v) => !v)}
        className="ml-auto flex items-center gap-2 px-4 py-3 rounded-full bg-gradient-to-r from-blue-600 to-cyan-500 dark:from-blue-600 dark:to-teal-500 text-white font-semibold text-sm shadow-lg shadow-blue-500/30 cursor-pointer"
      >
        {open ? <X size={18} /> : <Sparkles size={18} />}
        <span>{open ? 'Close AI' : 'Ask SmartWater AI'}</span>
      </motion.button>
    </div>
  );
}