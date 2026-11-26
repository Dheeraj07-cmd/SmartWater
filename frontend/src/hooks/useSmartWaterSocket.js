import { useEffect, useRef, useState } from 'react';
import { Client } from '@stomp/stompjs';

export function useSmartWaterSocket({ token, role, householdId, onNotification }) {
  const [connected, setConnected] = useState(false);
  const clientRef = useRef(null);
  const callbackRef = useRef(onNotification);
  callbackRef.current = onNotification;

  useEffect(() => {
    if (!token) {
      setConnected(false);
      return;
    }

    const wsProtocol = window.location.protocol === 'https:' ? 'wss:' : 'ws:';
    const wsUrl = import.meta.env.VITE_WS_URL || `${wsProtocol}//localhost:8080/ws-native`;

    const client = new Client({
      brokerURL: wsUrl,
      connectHeaders: {
        Authorization: `Bearer ${token}`,
      },
      reconnectDelay: 5000,
      onConnect: () => {
        setConnected(true);

        client.subscribe('/user/queue/notifications', (msg) => {
          callbackRef.current?.(JSON.parse(msg.body));
        });

        client.subscribe('/topic/announcements', (msg) => {
          callbackRef.current?.(JSON.parse(msg.body));
        });

        if (householdId) {
          client.subscribe(`/topic/household/${householdId}/usage`, (msg) => {
            callbackRef.current?.(JSON.parse(msg.body));
          });
        }

        if (role === 'ROLE_ADMIN') {
          client.subscribe('/topic/admin/alerts', (msg) => callbackRef.current?.(JSON.parse(msg.body)));
          client.subscribe('/topic/admin/readings', (msg) => callbackRef.current?.(JSON.parse(msg.body)));
          client.subscribe('/topic/admin/tickets', (msg) => callbackRef.current?.(JSON.parse(msg.body)));
        }
      },
      onDisconnect: () => setConnected(false),
      onWebSocketClose: () => setConnected(false),
      onStompError: (frame) => {
        console.error('STOMP error:', frame.headers['message']);
        setConnected(false);
      },
    });

    client.activate();
    clientRef.current = client;

    return () => {
      client.deactivate();
    };
  }, [token, role, householdId]);

  return { connected };
}