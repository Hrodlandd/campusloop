import { useCallback, useEffect, useRef, useState } from "react";
import { ArrowLeft, ArrowUpRight, MessageCircle, Send, ShieldCheck } from "lucide-react";
import { Link, useParams } from "react-router-dom";
import { apiRequest } from "../api";
import { useAuth } from "../auth/AuthContext";
import { ErrorMessage, Loading } from "../components/Feedback";

export default function ChatPage() {
  const { requestId } = useParams();
  const { user, token } = useAuth();
  const [conversation, setConversation] = useState(null);
  const [message, setMessage] = useState("");
  const [loading, setLoading] = useState(true);
  const [sending, setSending] = useState(false);
  const [error, setError] = useState("");
  const messagesEnd = useRef(null);
  const requestInFlight = useRef(false);
  const lastMessageId = useRef(null);

  const loadConversation = useCallback(async (showError = true) => {
    if (requestInFlight.current || (!showError && document.hidden)) return;
    requestInFlight.current = true;
    try {
      const afterId = lastMessageId.current;
      const query = afterId === null ? "" : `?afterId=${afterId}`;
      const result = await apiRequest(`/api/requests/${requestId}/chat${query}`, { token });
      if (afterId === null) {
        setConversation(result);
      } else if (result.messages?.length) {
        setConversation((current) => current ? ({
          ...result,
          messages: [...current.messages, ...result.messages],
        }) : result);
      }
      if (result.messages?.length) lastMessageId.current = result.messages.at(-1).id;
      if (showError) setError("");
    } catch (cause) {
      if (showError) setError(cause.message);
    } finally {
      setLoading(false);
      requestInFlight.current = false;
    }
  }, [requestId, token]);

  useEffect(() => {
    loadConversation();
    const interval = window.setInterval(() => loadConversation(false), 5000);
    return () => window.clearInterval(interval);
  }, [loadConversation]);

  useEffect(() => {
    messagesEnd.current?.scrollIntoView({ behavior: "smooth", block: "end" });
  }, [conversation?.messages?.length]);

  async function sendMessage(event) {
    event.preventDefault();
    const content = message.trim();
    if (!content || sending) return;
    setSending(true);
    setError("");
    try {
      await apiRequest(`/api/requests/${requestId}/messages`, {
        method: "POST",
        token,
        body: JSON.stringify({ content }),
      });
      setMessage("");
      await loadConversation();
    } catch (cause) {
      setError(cause.message);
    } finally {
      setSending(false);
    }
  }

  if (loading) return <div className="page-wrap"><Loading label="Opening your conversation..." /></div>;
  if (!conversation) {
    return <div className="page-wrap detail-not-found"><MessageCircle size={34} /><h1>Chat isn't available.</h1><ErrorMessage>{error}</ErrorMessage><Link className="button button-primary" to="/dashboard">Back to dashboard</Link></div>;
  }

  return (
    <div className="page-wrap chat-page">
      <Link to="/dashboard?tab=sent" className="back-link"><ArrowLeft size={16} /> Back to dashboard</Link>
      <section className="chat-panel">
        <header className="chat-header">
          <div className="chat-avatar">{conversation.otherParticipantName?.charAt(0)?.toUpperCase() ?? "C"}</div>
          <div className="chat-header-copy"><span className="eyebrow">CAMPUSLOOP CHAT</span><h1>{conversation.otherParticipantName}</h1><Link to={`/listings/${conversation.listingId}`}>{conversation.listingTitle} <ArrowUpRight size={13} /></Link></div>
          <span className="chat-secure"><ShieldCheck size={16} /> Accepted request</span>
        </header>
        <div className="chat-context"><MessageCircle size={16} /><span>This chat is just between you and the other student. Arrange a safe campus handover here.</span></div>
        <ErrorMessage>{error}</ErrorMessage>
        <div className="chat-messages" aria-live="polite">
          {conversation.messages.length === 0 ? (
            <div className="chat-empty"><MessageCircle size={24} aria-hidden="true" /><strong>Say hello and get things going.</strong><p>Talk about the item and arrange a time to meet on campus.</p></div>
          ) : conversation.messages.map((item) => {
            const ownMessage = item.senderId === user.id;
            return (
              <article key={item.id} className={`chat-message ${ownMessage ? "chat-message-own" : ""}`}>
                {!ownMessage && <span className="chat-sender">{item.senderName}</span>}
                <p>{item.content}</p>
                <time dateTime={item.createdAt}>{new Date(item.createdAt).toLocaleString(undefined, { month: "short", day: "numeric", hour: "numeric", minute: "2-digit" })}</time>
              </article>
            );
          })}
          <div ref={messagesEnd} />
        </div>
        <form className="chat-compose" onSubmit={sendMessage}>
          <label className="sr-only" htmlFor="chat-message">Write a message</label>
          <input id="chat-message" value={message} onChange={(event) => setMessage(event.target.value)} maxLength={2000} placeholder="Write a message..." autoComplete="off" />
          <button type="submit" className="button button-primary" disabled={sending || !message.trim()} aria-label="Send message">{sending ? "Sending..." : <><span>Send</span><Send size={16} /></>}</button>
        </form>
        <p className="chat-footnote">Be thoughtful. Meet in a public place on campus.</p>
      </section>
    </div>
  );
}
