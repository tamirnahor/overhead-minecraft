package com.englishroom.overhead.lesson.service;

import java.util.concurrent.atomic.AtomicInteger;
import java.util.concurrent.atomic.AtomicLong;

public final class LessonMetrics {
    private final AtomicInteger totalLessonsStarted = new AtomicInteger(0);
    private final AtomicInteger totalLessonsCompleted = new AtomicInteger(0);
    private final AtomicInteger activeLessons = new AtomicInteger(0);
    private final AtomicInteger totalStepsCompleted = new AtomicInteger(0);
    private final AtomicLong totalLessonDuration = new AtomicLong(0L);

    public void incrementLessonsStarted() {
        this.totalLessonsStarted.incrementAndGet();
        this.activeLessons.incrementAndGet();
    }

    public void incrementLessonsCompleted() {
        this.totalLessonsCompleted.incrementAndGet();
        this.activeLessons.decrementAndGet();
    }

    public void incrementStepsCompleted() {
        this.totalStepsCompleted.incrementAndGet();
    }

    public void addLessonDuration(long duration) {
        this.totalLessonDuration.addAndGet(duration);
    }

    public int getTotalLessonsStarted() {
        return this.totalLessonsStarted.get();
    }

    public int getTotalLessonsCompleted() {
        return this.totalLessonsCompleted.get();
    }

    public int getActiveLessons() {
        return this.activeLessons.get();
    }

    public int getTotalStepsCompleted() {
        return this.totalStepsCompleted.get();
    }

    public long getTotalLessonDuration() {
        return this.totalLessonDuration.get();
    }

    public double getAverageLessonDuration() {
        int completed = this.totalLessonsCompleted.get();
        return completed > 0 ? (double) this.totalLessonDuration.get() / (double) completed : 0.0;
    }
}

