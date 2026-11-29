package com.tnbank.mobile.ui.chat;
import androidx.lifecycle.LiveData;import androidx.lifecycle.MutableLiveData;import androidx.lifecycle.ViewModel;
import com.tnbank.mobile.core.di.AppContainer;import com.tnbank.mobile.core.model.AppError;import com.tnbank.mobile.core.model.ResultCallback;import com.tnbank.mobile.domain.model.ChatMessage;import com.tnbank.mobile.domain.model.ChatReply;import java.util.ArrayList;import java.util.List;
public final class ChatViewModel extends ViewModel{
    public static final class State{public final List<ChatMessage>messages;public final boolean loading;public final String error,lastFailed,sessionId;
        State(List<ChatMessage>m,boolean l,String e,String f,String s){messages=m;loading=l;error=e;lastFailed=f;sessionId=s;}}
    private final MutableLiveData<State>state=new MutableLiveData<>(new State(new ArrayList<>(),false,"","",""));public LiveData<State>getState(){return state;}
    public void send(String text){String value=text==null?"":text.trim();if(value.isEmpty()||value.length()>500)return;State before=state.getValue();List<ChatMessage>pending=new ArrayList<>(before.messages);pending.add(new ChatMessage("USER",value,"","","",""));state.setValue(new State(pending,true,"",value,before.sessionId));
        AppContainer.getChatRepository().send(before.sessionId,value,new ResultCallback<ChatReply>(){@Override public void onSuccess(ChatReply r){List<ChatMessage>done=new ArrayList<>(state.getValue().messages);done.add(new ChatMessage("ASSISTANT",r.getText(),r.getIntent(),r.getDeepLink(),r.getLabel(),r.getProvider()));state.setValue(new State(done,false,"","",r.getSessionId()));}
        @Override public void onError(AppError e){State s=state.getValue();state.setValue(new State(s.messages,false,e.getUserMessage(),value,s.sessionId));}});}
    public void retry(){State s=state.getValue();if(!s.lastFailed.isEmpty()){List<ChatMessage>copy=new ArrayList<>(s.messages);if(!copy.isEmpty()&&"USER".equals(copy.get(copy.size()-1).getRole()))copy.remove(copy.size()-1);state.setValue(new State(copy,false,"","",s.sessionId));send(s.lastFailed);}}
}
