package campus.melody.service;

import jakarta.servlet.http.HttpSession;
import jakarta.servlet.http.HttpSessionEvent;
import jakarta.servlet.http.HttpSessionListener;
import org.springframework.stereotype.Component;

import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;

@Component
public class LoginSessionService implements HttpSessionListener {
    private final Map<String, HttpSession> activeSessions = new ConcurrentHashMap<>();
    private final Map<String, String> accountBySessionId = new ConcurrentHashMap<>();

    public void replace(String accountKey, HttpSession session) {
        HttpSession previous;
        synchronized (this) {
            previous = activeSessions.put(accountKey, session);
            accountBySessionId.put(session.getId(), accountKey);
        }
        if (previous != null && !previous.getId().equals(session.getId())) {
            try {
                previous.invalidate();
            } catch (IllegalStateException ignored) {
                // The previous session has already expired.
            }
        }
    }

    @Override
    public void sessionDestroyed(HttpSessionEvent event) {
        String accountKey = accountBySessionId.remove(event.getSession().getId());
        if (accountKey != null) {
            activeSessions.remove(accountKey, event.getSession());
        }
    }
}
