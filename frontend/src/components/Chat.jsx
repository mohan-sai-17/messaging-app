import React, { useEffect, useState, useCallback } from 'react';
import { useAuth } from '../context/AuthContext';
import { messageService } from '../services/messageService';
import webSocketService from '../services/webSocketService';
import { decryptMessage } from '../services/cryptoService';
import ConversationList from './ConversationList';
import ChatWindow from './ChatWindow';
import styles from './Chat.module.css';

export default function Chat() {
  const { user, logout }                          = useAuth();
  const [conversations, setConversations]         = useState([]);
  const [activeConversation, setActiveConversation] = useState(null);
  const [messages, setMessages]                   = useState([]);
  const [wsConnected, setWsConnected]             = useState(false);

  // ─── WebSocket Setup ─────────────────────────────────────────────────────

  useEffect(() => {
    webSocketService.connect(
      user.token,
      handleIncomingMessage,
      () => setWsConnected(true)
    );

    return () => {
      webSocketService.disconnect();
      setWsConnected(false);
    };
  }, [user.token]);

  /**
   * Handles incoming real-time messages from WebSocket.
   * Decrypts the message client-side using the user's private key (from localStorage).
   */
  const handleIncomingMessage = useCallback(async (msg) => {
    try {
      let decryptedText = '[Encrypted message]';
      if (msg.encryptedContent && msg.encryptedKey && msg.iv) {
        decryptedText = await decryptMessage(
          msg.encryptedContent,
          msg.encryptedKey,
          msg.iv,
          user.privateKey
        );
      }
      const enriched = { ...msg, plaintext: decryptedText };

      // Append to active conversation if it matches
      setMessages(prev =>
        msg.conversationId === activeConversation?.id
          ? [...prev, enriched]
          : prev
      );

      // Update conversation list last message preview
      setConversations(prev =>
        prev.map(c => c.id === msg.conversationId ? { ...c, lastMessage: enriched } : c)
      );
    } catch (err) {
      console.error('Decryption failed:', err);
    }
  }, [activeConversation?.id, user.privateKey]);

  // ─── Load Conversations ───────────────────────────────────────────────────

  useEffect(() => {
    messageService.getConversations().then(setConversations).catch(console.error);
  }, []);

  // ─── Load Messages for Active Conversation ────────────────────────────────

  useEffect(() => {
    if (!activeConversation) return;

    messageService.getMessages(activeConversation.id).then(async (msgs) => {
      const decrypted = await Promise.all(
        msgs.map(async (msg) => {
          try {
            const plaintext = await decryptMessage(
              msg.encryptedContent,
              msg.encryptedKey,
              msg.iv,
              user.privateKey
            );
            return { ...msg, plaintext };
          } catch {
            return { ...msg, plaintext: '[Could not decrypt]' };
          }
        })
      );
      setMessages(decrypted);
    });
  }, [activeConversation, user.privateKey]);

  // ─── Start New Conversation ───────────────────────────────────────────────

  const startConversation = (recipient) => {
    const existing = conversations.find(c =>
      c.participants.some(p => p.id === recipient.id)
    );
    if (existing) {
      setActiveConversation(existing);
    } else {
      // New conversation — will be created when first message is sent
      setActiveConversation({
        id: null,
        participants: [
          { id: user.userId, username: user.username },
          recipient,
        ],
        isNew: true,
        recipient,
      });
      setMessages([]);
    }
  };

  const handleConversationCreated = (conversation) => {
    setConversations(prev => [conversation, ...prev]);
    setActiveConversation(conversation);
  };

  // ─── Render ──────────────────────────────────────────────────────────────

  return (
    <div className={styles.layout}>
      {/* Sidebar */}
      <aside className={styles.sidebar}>
        <div className={styles.sidebarHeader}>
          <div className={styles.userInfo}>
            <div className={styles.avatar}>{user.username[0].toUpperCase()}</div>
            <div>
              <strong>{user.username}</strong>
              <span className={wsConnected ? styles.online : styles.offline}>
                {wsConnected ? '● Connected' : '○ Connecting...'}
              </span>
            </div>
          </div>
          <button onClick={logout} className={styles.logoutBtn} title="Logout">↩</button>
        </div>

        <ConversationList
          conversations={conversations}
          activeId={activeConversation?.id}
          currentUserId={user.userId}
          onSelect={setActiveConversation}
          onNewChat={startConversation}
        />
      </aside>

      {/* Main chat area */}
      <main className={styles.main}>
        {activeConversation ? (
          <ChatWindow
            conversation={activeConversation}
            messages={messages}
            currentUser={user}
            onConversationCreated={handleConversationCreated}
            onMessageSent={(msg) => setMessages(prev => [...prev, msg])}
          />
        ) : (
          <div className={styles.empty}>
            <span>🔒</span>
            <h2>Select a conversation</h2>
            <p>All messages are end-to-end encrypted</p>
          </div>
        )}
      </main>
    </div>
  );
}
