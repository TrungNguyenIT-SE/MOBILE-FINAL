package com.tnbank.mobile.domain.model;
public final class ChatMessage{
    private final String role,content,intent,deepLink,label,provider;
    public ChatMessage(String role,String content,String intent,String deepLink,String label,String provider){this.role=role;this.content=content;this.intent=intent;this.deepLink=deepLink;this.label=label;this.provider=provider;}
    public String getRole(){return role;}public String getContent(){return content;}public String getIntent(){return intent;}
    public String getDeepLink(){return deepLink;}public String getLabel(){return label;}public String getProvider(){return provider;}
}
