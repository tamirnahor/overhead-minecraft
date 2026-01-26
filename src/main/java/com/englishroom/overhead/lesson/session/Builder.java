package com.englishroom.overhead.lesson.session;

import com.englishroom.overhead.lesson.model.Lesson;

import java.util.ArrayList;
import java.util.List;
import java.util.UUID;

/**
 * Builder for creating LessonSession instances.
 * Note: LessonSession also has an inner Builder class that can be used via LessonSession.builder()
 */
public class Builder {
    private UUID teacherId;
    private Lesson lesson;
    private List<UUID> students = new ArrayList<>();
    private Mode mode = Mode.REAL;

    public Builder teacherId(UUID teacherId) {
        this.teacherId = teacherId;
        return this;
    }

    public Builder lesson(Lesson lesson) {
        this.lesson = lesson;
        return this;
    }

    public Builder students(List<UUID> students) {
        this.students = new ArrayList<>(students);
        return this;
    }

    public Builder addStudent(UUID studentId) {
        this.students.add(studentId);
        return this;
    }

    public Builder mode(Mode mode) {
        this.mode = mode;
        return this;
    }

    public LessonSession build() {
        if (this.teacherId == null) {
            throw new IllegalArgumentException("Teacher ID is required");
        }
        if (this.lesson == null) {
            throw new IllegalArgumentException("Lesson is required");
        }
        return new LessonSession(this.teacherId, this.lesson, this.students, this.mode);
    }
}

