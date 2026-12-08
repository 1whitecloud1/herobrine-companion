package com.whitecloud233.modid.herobrine_companion.client.desktop.awareness;

import java.util.ArrayDeque;
import java.util.random.RandomGenerator;

/** Shared budget for ordinary desktop sources; synchronized for client, request and receipt checks. */
public final class DesktopCompanionshipSchedule {
    public static final long SECOND = 1_000_000_000L, MINUTE = 60 * SECOND, HOUR = 60 * MINUTE;
    public enum Suppression { NONE, QUIET_MODE, MANUAL_PAUSE, LOW_DISTURBANCE, PENDING, RECENT_CHAT, INTERVAL, DISPLAY_QUOTA, QUESTION_LIMIT }
    public record Budget(DesktopAwarenessPolicy.Companionship mode, int lines, int lineLimit, int requests, int requestLimit,
                         int questions, boolean reserved, long cooldownSeconds, long pauseSeconds, long lowDisturbanceSeconds) { }
    private final ArrayDeque<Long> spoken = new ArrayDeque<>(), requests = new ArrayDeque<>(), questions = new ArrayDeque<>();
    private long nextAllowed = Long.MIN_VALUE, pauseUntil = Long.MIN_VALUE, quietUntil = Long.MIN_VALUE, chatAfter = Long.MIN_VALUE;
    private long feedbackAfter = Long.MIN_VALUE, unansweredAt = Long.MIN_VALUE;
    private int unanswered;
    private boolean reserved, lastQuestion;
    private int reduction;
    private long explicitAfter = Long.MIN_VALUE, statusAfter = Long.MIN_VALUE;

    public synchronized boolean ready(long now, DesktopAwarenessPolicy.Companionship mode, boolean question) {
        return suppression(now, mode, question) == Suppression.NONE;
    }
    public synchronized Suppression suppression(long now, DesktopAwarenessPolicy.Companionship mode, boolean question) {
        advance(now);
        if (mode.hourlyLines == 0) return Suppression.QUIET_MODE;
        if (now < pauseUntil) return Suppression.MANUAL_PAUSE;
        if (now < quietUntil) return Suppression.LOW_DISTURBANCE;
        if (reserved) return Suppression.PENDING;
        if (now < chatAfter) return Suppression.RECENT_CHAT;
        if (now < nextAllowed) return Suppression.INTERVAL;
        if (spoken.size() >= mode.hourlyLines) return Suppression.DISPLAY_QUOTA;
        if (question && (lastQuestion || (questions.size() + 1) * 3 > spoken.size() + 1)) return Suppression.QUESTION_LIMIT;
        return Suppression.NONE;
    }
    public synchronized Budget snapshot(long now, DesktopAwarenessPolicy.Companionship mode) {
        advance(now);
        return new Budget(mode, spoken.size(), mode.hourlyLines, requests.size(), mode.hourlyRequests, questions.size(), reserved,
                remaining(Math.max(nextAllowed, chatAfter), now), remaining(pauseUntil, now), remaining(quietUntil, now));
    }
    public synchronized void advance(long now) {
        prune(spoken, now); prune(requests, now); prune(questions, now);
        if (unansweredAt != Long.MIN_VALUE && now - unansweredAt >= 2 * MINUTE) {
            unansweredAt = Long.MIN_VALUE;
            if (++unanswered >= 2) { quietUntil = now + 30 * MINUTE; unanswered = 0; }
        }
    }
    public synchronized boolean reserve(long now, DesktopAwarenessPolicy.Companionship mode, boolean question) {
        if (!ready(now, mode, question)) return false;
        reserved = true;
        return true;
    }
    public synchronized boolean request(long now, DesktopAwarenessPolicy.Companionship mode) {
        prune(requests, now);
        if (requests.size() >= mode.hourlyRequests) return false;
        requests.addLast(now);
        return true;
    }
    public synchronized void delivered(long now, DesktopAwarenessPolicy.Companionship mode, boolean question, RandomGenerator random) {
        reserved = false;
        spoken.addLast(now);
        if (question) questions.addLast(now);
        lastQuestion = question;
        nextAllowed = now + (long) ((mode.minMinutes + random.nextDouble() * (mode.maxMinutes - mode.minMinutes)) * MINUTE);
        unansweredAt = now;
    }
    public synchronized void failed(long now) { reserved = false; nextAllowed = Math.max(nextAllowed, now + 30 * SECOND); }
    public synchronized void abandon() { reserved = false; }
    public synchronized boolean deliveryAllowed(long now, DesktopAwarenessPolicy.Companionship mode, boolean question) {
        advance(now);
        return mode.hourlyLines > 0 && now >= pauseUntil && now >= quietUntil && now >= chatAfter && spoken.size() < mode.hourlyLines
                && (!question || !lastQuestion && (questions.size() + 1) * 3 <= spoken.size() + 1);
    }
    public synchronized boolean requestReady(long now, DesktopAwarenessPolicy.Companionship mode) {
        prune(requests, now);
        return requests.size() < mode.hourlyRequests;
    }
    public synchronized boolean explicitReady(long now) {
        if (now < explicitAfter) return false;
        explicitAfter = now + 8 * SECOND;
        return true;
    }
    public synchronized void lowerForRun() { reduction = Math.min(3, reduction + 1); }
    public synchronized DesktopAwarenessPolicy.Companionship effective(DesktopAwarenessPolicy.Companionship selected) {
        return DesktopAwarenessPolicy.Companionship.values()[Math.max(0, selected.ordinal() - reduction)];
    }
    public synchronized boolean statusReady(long now) { return now >= statusAfter; }
    public synchronized void statusDelivered(long now) { statusAfter = now + 8 * SECOND; }
    public synchronized void suspend(long now) { unansweredAt = Long.MIN_VALUE; }
    public synchronized boolean feedbackReady(long now) { return now >= feedbackAfter; }
    public synchronized void feedbackDelivered(long now) { feedbackAfter = now + 8 * SECOND; }
    public synchronized void userResponded(long now) {
        unanswered = 0; unansweredAt = Long.MIN_VALUE; quietUntil = Long.MIN_VALUE;
        chatFinished(now);
    }
    public synchronized void chatFinished(long now) {
        chatAfter = Math.max(chatAfter, now + 2 * MINUTE);
        nextAllowed = Math.max(nextAllowed, chatAfter);
    }
    public synchronized void pause(long now, long duration) { pauseUntil = now + duration; }
    public synchronized boolean paused(long now) { return now < pauseUntil; }
    public synchronized boolean lowDisturbance(long now) { advance(now); return now < quietUntil; }
    public synchronized void resume(long now) { pauseUntil = quietUntil = Long.MIN_VALUE; userResponded(now); }
    private static long remaining(long until, long now) { return until <= now ? 0 : (until - now - 1) / SECOND + 1; }
    private static void prune(ArrayDeque<Long> queue, long now) { while (!queue.isEmpty() && now - queue.peekFirst() >= HOUR) queue.removeFirst(); }
}
