package com.englishroom.overhead.lesson.session;

import java.util.ArrayList;
import java.util.Collections;
import java.util.HashSet;
import java.util.List;
import java.util.Optional;
import java.util.Random;
import java.util.Set;
import java.util.UUID;

public final class StudentCycle {
    private final List<UUID> roster;
    private final Set<UUID> visited = new HashSet<>();
    private UUID current;
    private int round = 1;
    private int currentIndex = -1;
    private boolean roundCompleted = false;

    public StudentCycle(List<UUID> students) {
        this.roster = new ArrayList<>(students);
    }

    public void reset() {
        this.visited.clear();
        this.current = null;
        this.currentIndex = -1;
        this.roundCompleted = false;
    }

    public Optional<UUID> getCurrent() {
        return Optional.ofNullable(this.current);
    }

    public Optional<UUID> nextRandom() {
        if (this.roster.isEmpty()) {
            return Optional.empty();
        }
        ++this.currentIndex;
        if (this.currentIndex >= this.roster.size()) {
            this.roundCompleted = true;
            return Optional.empty();
        }
        UUID chosen = this.roster.get(this.currentIndex);
        this.current = chosen;
        this.visited.add(chosen);
        return Optional.of(chosen);
    }

    public boolean isComplete() {
        return !this.roster.isEmpty() && this.visited.containsAll(this.roster);
    }

    public List<UUID> getVisited() {
        return Collections.unmodifiableList(new ArrayList<>(this.visited));
    }

    public List<UUID> getRoster() {
        return Collections.unmodifiableList(this.roster);
    }

    public int getRound() {
        return this.round;
    }

    public boolean isRoundCompleted() {
        return this.roundCompleted;
    }

    public void resetRoundCompleted() {
        this.roundCompleted = false;
    }

    public void shuffleRoster() {
        Collections.shuffle(this.roster, new Random());
    }

    public void startNewRound() {
        ++this.round;
        this.visited.clear();
        this.currentIndex = -1;
        this.current = null;
        this.roundCompleted = false;
    }

    public void addToRoster(UUID studentId) {
        if (!this.roster.contains(studentId)) {
            this.roster.add(studentId);
        }
    }

    public void removeFromRoster(UUID studentId) {
        int originalIndex = this.roster.indexOf(studentId);
        boolean wasRemoved = this.roster.remove(studentId);
        if (!wasRemoved) {
            return;
        }
        this.visited.remove(studentId);
        if (studentId.equals(this.current)) {
            this.current = null;
        }
        if (originalIndex >= 0 && originalIndex <= this.currentIndex && this.currentIndex > 0) {
            --this.currentIndex;
        }
    }
}

