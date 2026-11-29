package com.tnbank.mobile.domain.repository;
import com.tnbank.mobile.core.model.ResultCallback;import com.tnbank.mobile.domain.model.ChatMessage;import com.tnbank.mobile.domain.model.ChatReply;import java.util.List;
public interface ChatRepository{
    void send(String sessionId,String message,ResultCallback<ChatReply>callback);
    void history(String sessionId,ResultCallback<List<ChatMessage>>callback);
}
