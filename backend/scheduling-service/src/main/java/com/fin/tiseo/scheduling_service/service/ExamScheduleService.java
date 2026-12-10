package com.fin.tiseo.scheduling_service.service;

import com.fin.tiseo.scheduling_service.entity.Exam;
import com.fin.tiseo.scheduling_service.entity.Lecture;
import com.fin.tiseo.scheduling_service.entity.Room;
import com.fin.tiseo.scheduling_service.entity.ScheduledItem;
import com.fin.tiseo.scheduling_service.repository.ExamRepository;
import com.fin.tiseo.scheduling_service.repository.LectureRepository;
import java.time.DayOfWeek;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;
import lombok.RequiredArgsConstructor;
import org.springframework.security.oauth2.jwt.Jwt;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Isolation;
import org.springframework.transaction.annotation.Transactional;
import java.util.HashSet;
import java.util.Set;

@Service
@RequiredArgsConstructor
public class ExamScheduleService {

    private final CurriculumClient curriculum;
    private final RoomService rooms;
    private final ExamRepository exams;
    private final LectureRepository lectures;

    @Transactional(isolation = Isolation.SERIALIZABLE)
    public ScheduleResult generate(
            LocalDate from, LocalDate to, String semester, Jwt jwt
    ) {
        LocalDateTime windowStart = from.atStartOfDay();
        LocalDateTime windowEnd = to.plusDays(1).atStartOfDay();

        List<Room> availableRooms = rooms.findAll().stream()
                .sorted(Comparator.comparing(Room::getId))
                .toList();
        List<Exam> bookedExams = new ArrayList<>(
                exams.findByStartTimeLessThanAndEndTimeGreaterThan(
                        windowEnd.plusDays(1), windowStart.minusDays(1)));
        List<Lecture> bookedLectures =
                lectures.findByStartTimeLessThanAndEndTimeGreaterThan(windowEnd, windowStart);

        List<Exam> created = new ArrayList<>();
        List<String> unscheduled = new ArrayList<>();

        for (var program : curriculum.findPrograms(jwt)) {
            var subjects = curriculum.findSubjects(program.id(), jwt);

            for (var subject : subjects) {
                if (!semester.equals(subject.semester())
                        || bookedExams.stream().anyMatch(exam ->
                        exam.getSubjectId().equals(subject.id())
                                && !exam.getStartTime().isBefore(windowStart)
                                && exam.getStartTime().isBefore(windowEnd))) {
                    continue;
                }

                var professors = curriculum.findAssignments(subject.id(), jwt).stream()
                        .filter(assignment -> "PROF".equals(assignment.role()))
                        .toList();

                if (professors.size() != 1) {
                    unscheduled.add(subject.name() + " — predmet mora imati jednog profesora.");
                    continue;
                }

                int studentCount = curriculum.countEnrolledStudents(subject.id(), jwt);
                List<Room> suitableRooms = availableRooms.stream()
                        .filter(room -> room.getCapacity() >= studentCount)
                        .toList();

                if (suitableRooms.isEmpty()) {
                    unscheduled.add(subject.name() + " — nema učionice dovoljnog kapaciteta.");
                    continue;
                }

                List<Long> cohortSubjectIds = subjects.stream()
                        .filter(other -> other.studyYear().equals(subject.studyYear()))
                        .map(CurriculumClient.Subject::id)
                        .toList();

                Set<LocalDate> blockedDays = new HashSet<>();
                for (Exam booked : bookedExams) {
                    if (cohortSubjectIds.contains(booked.getSubjectId())) {
                        LocalDate examDay = booked.getStartTime().toLocalDate();
                        blockedDays.add(examDay.minusDays(1));
                        blockedDays.add(examDay);
                        blockedDays.add(examDay.plusDays(1));
                    }
                }

                Exam exam = findSlot(
                        subject.id(), professors.getFirst().teachingStaffId(),
                        from, to, suitableRooms, bookedExams, bookedLectures, blockedDays);
                if (exam == null) {
                    unscheduled.add(subject.name() + " — nema slobodnog termina.");
                } else {
                    created.add(exam);
                    bookedExams.add(exam);
                }
            }
        }

        exams.saveAll(created);
        return new ScheduleResult(created.size(), unscheduled);
    }

    private Exam findSlot(
            Long subjectId, Long professorId, LocalDate from, LocalDate to,
            List<Room> rooms, List<Exam> exams, List<Lecture> lectures,
            Set<LocalDate> blockedDays
    ) {
        for (LocalDate day = from; !day.isAfter(to); day = day.plusDays(1)) {
            if (blockedDays.contains(day)
                    || day.getDayOfWeek() == DayOfWeek.SATURDAY
                    || day.getDayOfWeek() == DayOfWeek.SUNDAY) {
                continue;
            }

            for (int hour = 7; hour < 21; hour++) {
                LocalDateTime start = day.atTime(hour, 0);
                LocalDateTime end = start.plusHours(1);

                for (Room room : rooms) {
                    boolean examConflict = exams.stream().anyMatch(exam ->
                            overlaps(exam, start, end)
                                    && (room.getId().equals(exam.getRoom().getId())
                                    || professorId.equals(exam.getTeachingStaffId())));

                    boolean lectureConflict = lectures.stream().anyMatch(lecture ->
                            room.getId().equals(lecture.getRoom().getId())
                                    && overlaps(lecture, start, end));

                    if (!examConflict && !lectureConflict) {
                        Exam exam = new Exam();
                        exam.setSubjectId(subjectId);
                        exam.setTeachingStaffId(professorId);
                        exam.setRoom(room);
                        exam.setStartTime(start);
                        exam.setEndTime(end);
                        return exam;
                    }
                }
            }
        }

        return null;
    }

    private boolean overlaps(ScheduledItem item, LocalDateTime start, LocalDateTime end) {
        return item.getStartTime().isBefore(end) && item.getEndTime().isAfter(start);
    }

    public record ScheduleResult(int created, List<String> unscheduled) {}
}