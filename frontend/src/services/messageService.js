import API from './authService';

export const messageService = {
  getConversations: ()                  => API.get('/messages/conversations').then(r => r.data),
  getMessages:      (conversationId)    => API.get(`/messages/conversation/${conversationId}`).then(r => r.data),
  sendMessage:      (payload)           => API.post('/messages/send', payload).then(r => r.data),
  searchUsers:      (query)             => API.get(`/users/search?query=${query}`).then(r => r.data),
  getUserById:      (id)                => API.get(`/users/${id}`).then(r => r.data),
  uploadFile:       (formData)          => API.post('/files/upload', formData, {
    headers: { 'Content-Type': 'multipart/form-data' }
  }).then(r => r.data),
};
