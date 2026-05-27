import React, { useEffect, useRef, useState } from 'react';
import { encryptMessage } from '../services/cryptoService';
import { messageService } from '../services/messageService';
import webSocketService from '../services/webSocketService';
import styles from './Chat.module.css';

export default function ChatWindow({
  conversation, messages, currentUser, onConversationCreated, onMessageSent
}) {
  const [text, setText]       = useState('');
  const [sending, setSending] = useState(false);
  const [uploading, setUploading] = useState(false);
  const bottomRef             = useRef(null);
  const fileInputRef          = useRef(null);

  // Auto-scroll to latest message
  useEffect(() => {
    bottomRef.current?.scrollIntoView({ behavior: 'smooth' });
  }, [messages]);

  // The other user in this conversation
  const recipient = conversation.participants.find(p => p.id !== currentUser.userId)
    || conversation.recipient;

  const handleSend = async (e) => {
    e.preventDefault();
    if (!text.trim() || !recipient?.publicKey) return;

    setSending(true);
    try {
      // Encrypt message client-side with recipient's RSA public key (Bouncy Castle generated)
      const { encryptedContent, encryptedKey, iv } = await encryptMessage(
        text.trim(),
        recipient.publicKey
      );

      const payload = {
        conversationId: conversation.isNew ? null : conversation.id,
        recipientId:    conversation.isNew ? recipient.id : null,
        encryptedContent,
        encryptedKey,
        iv,
        messageType: 'TEXT',
      };

      // Send via WebSocket if connected, otherwise fall back to REST
      if (webSocketService.isConnected() && !conversation.isNew) {
        webSocketService.sendMessage(payload);
      } else {
        const saved = await messageService.sendMessage(payload);
        if (conversation.isNew && saved.conversationId) {
          const updatedConv = await messageService.getConversations()
            .then(list => list.find(c => c.id === saved.conversationId));
          if (updatedConv) onConversationCreated(updatedConv);
        }
      }

      // Show message optimistically (plaintext for sender)
      onMessageSent({
        id: Date.now(),
        conversationId: conversation.id,
        senderUsername: currentUser.username,
        senderId: currentUser.userId,
        encryptedContent,
        encryptedKey,
        iv,
        messageType: 'TEXT',
        plaintext: text.trim(),
        createdAt: new Date().toISOString(),
        read: false,
      });

      setText('');
    } catch (err) {
      console.error('Failed to send message:', err);
      alert('Failed to send message. Please try again.');
    } finally {
      setSending(false);
    }
  };

  /**
   * Handles file upload to AWS S3.
   * After upload, the pre-signed URL is sent as a FILE message.
   */
  const handleFileUpload = async (e) => {
    const file = e.target.files[0];
    if (!file || !recipient?.publicKey) return;
    setUploading(true);

    try {
      const formData = new FormData();
      formData.append('file', file);
      const { url, fileName, s3Key } = await messageService.uploadFile(formData);

      // Encrypt the S3 URL so the server can't see which file was shared
      const { encryptedContent, encryptedKey, iv } = await encryptMessage(
        url,
        recipient.publicKey
      );

      const isImage = file.type.startsWith('image/');
      const payload = {
        conversationId: conversation.isNew ? null : conversation.id,
        recipientId:    conversation.isNew ? recipient.id : null,
        encryptedContent,
        encryptedKey,
        iv,
        messageType: isImage ? 'IMAGE' : 'FILE',
        fileUrl: s3Key,
        fileName: fileName,
      };

      const saved = await messageService.sendMessage(payload);

      onMessageSent({
        ...saved,
        plaintext: url,
        fileName,
        messageType: isImage ? 'IMAGE' : 'FILE',
      });
    } catch (err) {
      console.error('File upload failed:', err);
      alert('File upload failed. Check your AWS S3 configuration.');
    } finally {
      setUploading(false);
      fileInputRef.current.value = '';
    }
  };

  const formatTime = (dateStr) => {
    if (!dateStr) return '';
    return new Date(dateStr).toLocaleTimeString([], { hour: '2-digit', minute: '2-digit' });
  };

  return (
    <div className={styles.chatWindow}>
      {/* Header */}
      <div className={styles.chatHeader}>
        <div className={styles.avatar}>{recipient?.username?.[0]?.toUpperCase() || '?'}</div>
        <div>
          <strong>{recipient?.username || 'Unknown'}</strong>
          <span className={styles.encryptedBadge}>🔒 End-to-end encrypted</span>
        </div>
      </div>

      {/* Messages */}
      <div className={styles.messages}>
        {messages.map((msg, i) => {
          const isSent = msg.senderId === currentUser.userId || msg.senderUsername === currentUser.username;
          return (
            <div key={msg.id || i} className={`${styles.bubble} ${isSent ? styles.sent : styles.recv}`}>
              {msg.messageType === 'IMAGE' && msg.plaintext ? (
                <img src={msg.plaintext} alt={msg.fileName} className={styles.imageMsg} />
              ) : msg.messageType === 'FILE' && msg.plaintext ? (
                <a href={msg.plaintext} target="_blank" rel="noreferrer" className={styles.fileLink}>
                  📎 {msg.fileName || 'Download file'}
                </a>
              ) : (
                <span>{msg.plaintext || '🔒'}</span>
              )}
              <time>{formatTime(msg.createdAt)}</time>
            </div>
          );
        })}
        <div ref={bottomRef} />
      </div>

      {/* Input */}
      <form className={styles.inputBar} onSubmit={handleSend}>
        <input
          type="file"
          ref={fileInputRef}
          onChange={handleFileUpload}
          style={{ display: 'none' }}
          accept="image/*,.pdf,.doc,.docx,.txt,.zip"
        />
        <button
          type="button"
          className={styles.attachBtn}
          onClick={() => fileInputRef.current.click()}
          disabled={uploading}
          title="Attach file (uploaded to AWS S3)"
        >
          {uploading ? '⏳' : '📎'}
        </button>

        <input
          type="text"
          placeholder="Type a message..."
          value={text}
          onChange={e => setText(e.target.value)}
          onKeyDown={e => e.key === 'Enter' && !e.shiftKey && handleSend(e)}
          disabled={sending}
        />

        <button
          type="submit"
          className={styles.sendBtn}
          disabled={!text.trim() || sending}
        >
          {sending ? '...' : '➤'}
        </button>
      </form>
    </div>
  );
}
