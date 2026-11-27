import { useCallback, useEffect, useRef, useState } from 'react';
import { motion, AnimatePresence } from 'framer-motion';
import { Bell, X } from 'lucide-react';
import { useSmartWaterSocket } from '../hooks/useSmartWaterSocket';

const SEVERITY_STYLES = {
  CRITICAL: {
    border: 'border-l-red-500',
    toast: 'bg-red-50 dark:bg-red-950/90 border-red-200 dark:border-red-800 border-l-red-600',
  },
  WARNING: {
    border: 'border-l-amber-500',
    toast: 'bg-amber-50 dark:bg-amber-950/90 border-amber-200 dark:border-amber-800 border-l-amber-500',
  },
  SUCCESS: {
    border: 'border-l-emerald-500',
    toast: 'bg-emerald-50 dark:bg-emerald-950/90 border-emerald-200 dark:border-emerald-800 border-l-emerald-500',
  },
  INFO: {
    border: 'border-l-blue-500',
    toast: 'bg-blue-50 dark:bg-gray-900/95 border-blue-200 dark:border-gray-700 border-l-blue-500',
  },
};

export default function LiveNotificationBell({ token, role, householdId, onLiveEvent }) {
  const [notifications, setNotifications] = useState([]);
  const [unreadCount, setUnreadCount] = useState(0);
  const [dropdownOpen, setDropdownOpen] = useState(false);
  const [toast, setToast] = useState(null);
  const wrapperRef = useRef(null);

  useEffect(() => {
    const handleClickOutside = (event) => {
      if (wrapperRef.current && !wrapperRef.current.contains(event.target)) {
        setDropdownOpen(false);
      }
    };
    document.addEventListener('mousedown', handleClickOutside);
    return () => document.removeEventListener('mousedown', handleClickOutside);
  }, []);

  const handleIncoming = useCallback(
    (payload) => {
      setNotifications((prev) => [payload, ...prev].slice(0, 25));
      setUnreadCount((c) => c + 1);
      setToast(payload);
      onLiveEvent?.(payload);

      setTimeout(() => {
        setToast((current) => (current === payload ? null : current));
      }, 6000);
    },
    [onLiveEvent]
  );

  const { connected } = useSmartWaterSocket({
    token,
    role,
    householdId,
    onNotification: handleIncoming,
  });

  if (!token) return null;

  const toggleDropdown = () => {
    setDropdownOpen((prev) => {
      if (!prev) setUnreadCount(0);
      return !prev;
    });
  };

  const toastStyle = SEVERITY_STYLES[toast?.severity] || SEVERITY_STYLES.INFO;

  return (
    <div ref={wrapperRef} className="relative inline-block">
      {/* Bell Icon Trigger */}
      <motion.button
        whileHover={{ scale: 1.08 }}
        whileTap={{ scale: 0.92 }}
        type="button"
        onClick={toggleDropdown}
        aria-label="Notifications"
        title={connected ? 'Live notifications connected' : 'Reconnecting live notifications...'}
        className="relative p-2.5 rounded-full bg-white/80 dark:bg-gray-800/80 shadow-sm text-gray-700 dark:text-gray-300 border border-gray-100 dark:border-gray-700 hover:bg-white dark:hover:bg-gray-700/80 transition-colors cursor-pointer"
      >
        <Bell size={20} />

        {/* Live WebSocket Status Dot */}
        {/* <span
          className={`absolute bottom-1 right-1 w-2.5 h-2.5 rounded-full ring-2 ring-white dark:ring-gray-800 ${
            connected ? 'bg-emerald-500' : 'bg-gray-400'
          }`}
        /> */}

        {/* Unread Count Badge */}
        {unreadCount > 0 && (
          <span className="absolute -top-1 -right-1 min-w-[18px] h-[18px] px-1 flex items-center justify-center rounded-full bg-red-500 text-white text-[10px] font-bold shadow">
            {unreadCount > 99 ? '99+' : unreadCount}
          </span>
        )}
      </motion.button>

      {/* Dropdown Feed */}
      <AnimatePresence>
        {dropdownOpen && (
          <motion.div
            initial={{ opacity: 0, y: 10 }}
            animate={{ opacity: 1, y: 0 }}
            exit={{ opacity: 0, y: 10 }}
            className="absolute right-0 mt-3 w-80 sm:w-96 max-h-96 overflow-y-auto bg-white dark:bg-gray-800 border border-gray-100 dark:border-gray-700 rounded-2xl shadow-xl z-50"
          >
            <div className="px-4 py-3 border-b border-gray-100 dark:border-gray-700 flex items-center justify-between sticky top-0 bg-white/95 dark:bg-gray-800/95 backdrop-blur-sm">
              <div className="flex items-center gap-2">
                <span className="font-bold text-sm text-gray-900 dark:text-white">Notifications</span>
                <span
                  className={`text-[10px] font-bold px-2 py-0.5 rounded-full ${
                    connected
                      ? 'bg-emerald-100 text-emerald-700 dark:bg-emerald-900/40 dark:text-emerald-300'
                      : 'bg-gray-100 text-gray-600 dark:bg-gray-700 dark:text-gray-300'
                  }`}
                >
                  {connected ? 'Live' : 'Offline'}
                </span>
              </div>
              {notifications.length > 0 && (
                <button
                  type="button"
                  onClick={() => setNotifications([])}
                  className="text-xs font-semibold text-blue-600 dark:text-cyan-400 hover:underline cursor-pointer"
                >
                  Clear all
                </button>
              )}
            </div>

            {notifications.length === 0 ? (
              <div className="p-6 text-center text-sm text-gray-500 dark:text-gray-400">
                No live notifications yet.
              </div>
            ) : (
              notifications.map((n, i) => {
                const style = SEVERITY_STYLES[n.severity] || SEVERITY_STYLES.INFO;
                return (
                  <div
                    key={i}
                    className={`px-4 py-3 border-b border-gray-100 dark:border-gray-700/60 border-l-4 ${style.border} hover:bg-gray-50 dark:hover:bg-gray-700/40 transition-colors`}
                  >
                    <div className="text-xs font-bold text-gray-900 dark:text-white">{n.title}</div>
                    <div className="text-xs text-gray-600 dark:text-gray-300 mt-0.5 leading-relaxed">
                      {n.message}
                    </div>
                    <div className="text-[10.5px] text-gray-400 dark:text-gray-500 mt-1">
                      {n.type} • {n.timestamp ? new Date(n.timestamp).toLocaleTimeString() : ''}
                    </div>
                  </div>
                );
              })
            )}
          </motion.div>
        )}
      </AnimatePresence>

      {/* Live Toast Popup */}
      <AnimatePresence>
        {toast && (
          <motion.div
            initial={{ opacity: 0, x: 30 }}
            animate={{ opacity: 1, x: 0 }}
            exit={{ opacity: 0, x: 30 }}
            className={`fixed top-5 right-5 w-80 sm:w-96 rounded-xl border border-l-4 p-3.5 shadow-xl backdrop-blur-md z-[60] ${toastStyle.toast}`}
          >
            <div className="flex items-start justify-between gap-2">
              <strong className="text-sm text-gray-900 dark:text-white">{toast.title}</strong>
              <button
                type="button"
                onClick={() => setToast(null)}
                aria-label="Dismiss notification"
                className="text-gray-500 hover:text-gray-800 dark:text-gray-400 dark:hover:text-white cursor-pointer"
              >
                <X size={15} />
              </button>
            </div>
            <div className="text-xs text-gray-700 dark:text-gray-300 mt-1 leading-relaxed">
              {toast.message}
            </div>
          </motion.div>
        )}
      </AnimatePresence>
    </div>
  );
}