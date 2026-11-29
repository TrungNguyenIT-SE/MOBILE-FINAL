package com.tnbank.mobile.domain.model;
public final class ChatReply{
    private final String sessionId,text,intent,deepLink,label,provider,fallbackReason;
    public ChatReply(String sessionId,String text,String intent,String deepLink,String label,String provider,String fallbackReason){this.sessionId=sessionId;this.text=text;this.intent=intent;this.deepLink=deepLink;this.label=label;this.provider=provider;this.fallbackReason=fallbackReason;}
    public String getSessionId(){return sessionId;}public String getText(){return text;}public String getIntent(){return intent;}
    public String getDeepLink(){return deepLink;}public String getLabel(){return label;}public String getProvider(){return provider;}
    public String getFallbackReason(){return fallbackReason;}
}
