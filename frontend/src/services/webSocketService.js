import { Client } from '@stomp/stompjs';
import SockJS from 'sockjs-client';

/**
 * WebSocket Service using STOMP over SockJS.
 *
 * Establishes a persistent connection to the Spring Boot WebSocket endpoint.
 * Subscribes to the user's private message queue for real-time delivery.
 *
 * Protocol stack: SockJS → STOMP → Spring WebSocket broker
 */
class WebSocketService {
  constructor() {
    this.client = null;
    this.subscriptions = [];
  }

  /**
   * Connects to the WebSocket server.
   *
   * @param {string}   token         - JWT token for auth (sent in STOMP headers)
   * @param {Function} onMessage     - Callback invoked when a new message arrives
   * @param {Function} onConnect     - Optional callback on successful connection
   */
  connect(token, onMessage, onConnect) {
    this.client = new Client({
      // SockJS provides WebSocket fallback for environments that don't support it natively
      webSocketFactory: () => new SockJS('/ws'),

      // Pass JWT token in STOMP connect headers for server-side authentication
      connectHeaders: { Authorization: `Bearer ${token}` },

      reconnectDelay: 5000,

      onConnect: () => {
        console.log('[WebSocket] Connected');

        // Subscribe to personal message queue: /user/{username}/queue/messages
        const sub = this.client.subscribe('/user/queue/messages', (frame) => {
          const message = JSON.parse(frame.body);
          onMessage(message);
        });

        this.subscriptions.push(sub);
        if (onConnect) onConnect();
      },

      onDisconnect: () => console.log('[WebSocket] Disconnected'),
      onStompError:  (frame) => console.error('[WebSocket] STOMP error:', frame),
    });

    this.client.activate();
  }

  /**
   * Sends an encrypted message via WebSocket to /app/chat.send.
   * The server routes it to the recipient's /user/{username}/queue/messages.
   *
   * @param {Object} messagePayload - { conversationId/recipientId, encryptedContent, encryptedKey, iv, messageType }
   */
  sendMessage(messagePayload) {
    if (this.client && this.client.connected) {
      this.client.publish({
        destination: '/app/chat.send',
        body: JSON.stringify(messagePayload),
      });
    }
  }

  disconnect() {
    this.subscriptions.forEach(sub => sub.unsubscribe());
    this.subscriptions = [];
    if (this.client) {
      this.client.deactivate();
      this.client = null;
    }
  }

  isConnected() {
    return this.client?.connected ?? false;
  }
}

export default new WebSocketService();
