import React, { useState } from 'react';
import { messageService } from '../services/messageService';
import styles from './Chat.module.css';

export default function ConversationList({
  conversations, activeId, currentUserId, onSelect, onNewChat
}) {
  const [searchQuery, setSearchQuery] = useState('');
  const [searchResults, setSearchResults] = useState([]);
  const [searching, setSearching] = useState(false);

  const handleSearch = async (e) => {
    const q = e.target.value;
    setSearchQuery(q);
    if (q.trim().length < 2) { setSearchResults([]); return; }
    setSearching(true);
    try {
      const results = await messageService.searchUsers(q);
      setSearchResults(results);
    } catch (err) {
      console.error(err);
    } finally {
      setSearching(false);
    }
  };

  const handleSelectUser = (user) => {
    onNewChat(user);
    setSearchQuery('');
    setSearchResults([]);
  };

  // Get the other participant's name in a 1-on-1 chat
  const getOtherParticipant = (conv) =>
    conv.participants.find(p => p.id !== currentUserId) || conv.participants[0];

  return (
    <div className={styles.convList}>
      {/* Search to start a new conversation */}
      <div className={styles.searchBox}>
        <input
          type="text"
          placeholder="Search users..."
          value={searchQuery}
          onChange={handleSearch}
        />
      </div>

      {/* User search results */}
      {searchResults.length > 0 && (
        <div className={styles.searchResults}>
          {searchResults.map(u => (
            <div
              key={u.id}
              className={styles.searchItem}
              onClick={() => handleSelectUser(u)}
            >
              <div className={styles.avatar}>{u.username[0].toUpperCase()}</div>
              <span>{u.username}</span>
            </div>
          ))}
        </div>
      )}

      {/* Existing conversations */}
      {conversations.length === 0 && !searchQuery && (
        <p className={styles.noConv}>Search for users above to start chatting</p>
      )}

      {conversations.map(conv => {
        const other    = getOtherParticipant(conv);
        const lastMsg  = conv.lastMessage;
        return (
          <div
            key={conv.id}
            className={`${styles.convItem} ${activeId === conv.id ? styles.active : ''}`}
            onClick={() => onSelect(conv)}
          >
            <div className={styles.avatar}>{other?.username?.[0]?.toUpperCase() || '?'}</div>
            <div className={styles.convInfo}>
              <strong>{other?.username || 'Unknown'}</strong>
              <span className={styles.lastMsg}>
                {lastMsg ? (lastMsg.plaintext || '🔒 Encrypted') : 'No messages yet'}
              </span>
            </div>
          </div>
        );
      })}
    </div>
  );
}
