import React, { useCallback, useState } from 'react';
import { useSmartWaterSocket } from '../hooks/useSmartWaterSocket';

const SEVERITY_COLORS = {
  CRITICAL: { bg: '#fef2f2', border: '#ef4444', badge: '#dc2626' },
  WARNING: { bg: '#fffbeb', border: '#f59e0b', badge: '#d97706' },
  SUCCESS: { bg: '#f0fdf4', border: '#22c55e', badge: '#16a34a' },
  INFO: { bg: '#eff6ff', border: '#3b82f6', badge: '#2563eb' },
};

export default function LiveNotificationBell({ token, role, householdId, onLiveEvent }) {
  const [notifications, setNotifications] = useState([]);
  const [unreadCount, setUnreadCount] = useState(0);
  const [dropdownOpen, setDropdownOpen] = useState(false);
  const [toast, setToast] = useState(null);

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

  const toastStyle = SEVERITY_COLORS[toast?.severity] || SEVERITY_COLORS.INFO;

  return (
    <div style={{ position: 'relative', display: 'inline-block' }}>
      <button
        type="button"
        onClick={toggleDropdown}
        title={connected ? 'Live notifications connected' : 'Reconnecting live notifications...'}
        style={{
          position: 'relative',
          background: '#f1f5f9',
          border: '1px solid #cbd5e1',
          borderRadius: 999,
          padding: '6px 12px',
          cursor: 'pointer',
          display: 'flex',
          alignItems: 'center',
          gap: 6,
          fontSize: 13,
          fontWeight: 600,
          color: '#0f172a',
        }}
      >
        <span
          style={{
            width: 8,
            height: 8,
            borderRadius: '50%',
            background: connected ? '#22c55e' : '#94a3b8',
            display: 'inline-block',
          }}
        />
        <span>Live</span>
        {unreadCount > 0 && (
          <span
            style={{
              background: '#ef4444',
              color: '#ffffff',
              borderRadius: 999,
              padding: '1px 6px',
              fontSize: 11,
              fontWeight: 700,
            }}
          >
            {unreadCount}
          </span>
        )}
      </button>

      {/* Dropdown Feed */}
      {dropdownOpen && (
        <div
          style={{
            position: 'absolute',
            right: 0,
            top: 'calc(100% + 8px)',
            width: 340,
            maxHeight: 400,
            overflowY: 'auto',
            background: '#ffffff',
            border: '1px solid #e2e8f0',
            borderRadius: 12,
            boxShadow: '0 12px 32px rgba(15, 23, 42, 0.16)',
            zIndex: 1100,
          }}
        >
          <div
            style={{
              padding: '10px 14px',
              borderBottom: '1px solid #e2e8f0',
              display: 'flex',
              justifyContent: 'space-between',
              alignItems: 'center',
              fontWeight: 700,
              fontSize: 13,
            }}
          >
            <span>Real-Time Feed ({connected ? 'Online' : 'Offline'})</span>
            <button
              type="button"
              onClick={() => setNotifications([])}
              style={{
                background: 'none',
                border: 'none',
                color: '#0284c7',
                fontSize: 12,
                cursor: 'pointer',
              }}
            >
              Clear
            </button>
          </div>

          {notifications.length === 0 ? (
            <div style={{ padding: 20, textAlign: 'center', fontSize: 13, color: '#64748b' }}>
              No live notifications yet.
            </div>
          ) : (
            notifications.map((n, i) => {
              const colors = SEVERITY_COLORS[n.severity] || SEVERITY_COLORS.INFO;
              return (
                <div
                  key={i}
                  style={{
                    padding: '10px 14px',
                    borderBottom: '1px solid #f1f5f9',
                    borderLeft: `4px solid ${colors.border}`,
                  }}
                >
                  <div style={{ fontSize: 12.5, fontWeight: 700, color: '#0f172a' }}>{n.title}</div>
                  <div style={{ fontSize: 12.5, color: '#334155', marginTop: 2 }}>{n.message}</div>
                  <div style={{ fontSize: 10.5, color: '#94a3b8', marginTop: 4 }}>
                    {n.type} • {n.timestamp ? new Date(n.timestamp).toLocaleTimeString() : ''}
                  </div>
                </div>
              );
            })
          )}
        </div>
      )}

      {/* Live Toast Popup */}
      {toast && (
        <div
          style={{
            position: 'fixed',
            top: 20,
            right: 20,
            width: 340,
            background: toastStyle.bg,
            border: `1px solid ${toastStyle.border}`,
            borderLeft: `5px solid ${toastStyle.badge}`,
            borderRadius: 10,
            padding: '12px 14px',
            boxShadow: '0 10px 25px rgba(15, 23, 42, 0.15)',
            zIndex: 1200,
          }}
        >
          <div style={{ display: 'flex', justifyContent: 'space-between', alignItems: 'center' }}>
            <strong style={{ fontSize: 13, color: '#0f172a' }}>{toast.title}</strong>
            <button
              type="button"
              onClick={() => setToast(null)}
              style={{ background: 'none', border: 'none', cursor: 'pointer', fontSize: 13 }}
            >
              ✕
            </button>
          </div>
          <div style={{ fontSize: 12.5, color: '#334155', marginTop: 4 }}>{toast.message}</div>
        </div>
      )}
    </div>
  );
}