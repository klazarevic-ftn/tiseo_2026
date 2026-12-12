package com.fin.tiseo.scheduling_service.service;

import com.fin.tiseo.scheduling_service.entity.*;
import com.fin.tiseo.scheduling_service.repository.ExamRepository;
import com.fin.tiseo.scheduling_service.repository.LectureRepository;
import java.time.DayOfWeek;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.Period;
import java.time.temporal.TemporalAdjusters;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.stream.Collectors;
import java.util.stream.IntStream;
import lombok.RequiredArgsConstructor;
import org.springframework.http.HttpStatus;
import org.springframework.security.oauth2.jwt.Jwt;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Isolation;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.server.ResponseStatusException;

@Service
@RequiredArgsConstructor
public class LectureScheduleService {

    private final CurriculumClient curriculum;
    private final RoomService rooms;
    private final LectureRepository lectures;
    private final ExamRepository exams;

    @Transactional(isolation = Isolation.SERIALIZABLE)
    public ScheduleResult generate(LocalDate from, LocalDate to, String semester, Jwt jwt) {
        LocalDateTime start = from.atStartOfDay();
        LocalDateTime end = to.plusDays(1).atStartOfDay();
        List<Lecture> booked = new ArrayList<>(
                lectures.findByStartTimeLessThanAndEndTimeGreaterThan(end, start));
        List<Exam> bookedExams = exams.findByStartTimeLessThanAndEndTimeGreaterThan(end, start);
        List<Room> availableRooms = rooms.findAll();
        List<Lecture> created = new ArrayList<>();
        List<String> unscheduled = new ArrayList<>();
        Map<Long, Course> courses = new LinkedHashMap<>();
        Map<Long, Cohort> cohorts = new HashMap<>();

        List<LocalDate> weeks = weekStart(from)
                .datesUntil(to.plusDays(1), Period.ofWeeks(1))
                .filter(monday -> !monday.plusDays(4).isBefore(from))
                .toList();

        List<Long> semesterSubjectIds = new ArrayList<>();

        for (var program : curriculum.findPrograms(jwt)) {
            for (var subject : curriculum.findSubjects(program.id(), jwt)) {
                Cohort cohort = new Cohort(program.id(), subject.studyYear());
                cohorts.put(subject.id(), cohort);

                if (!semester.equals(subject.semester())) {
                    continue;
                }

                semesterSubjectIds.add(subject.id());

                var professors = curriculum.findAssignments(subject.id(), jwt).stream()
                        .filter(assignment -> "PROF".equals(assignment.role()))
                        .toList();

                if (professors.size() == 1) {
                    courses.put(subject.id(), new Course(
                            subject, cohort, professors.getFirst().teachingStaffId()));
                } else {
                    unscheduled.add(subject.name() + " — predmet mora imati jednog profesora.");
                }
            }
        }

        if (!semesterSubjectIds.isEmpty() && lectures.existsBySubjectIdIn(semesterSubjectIds)) {
            throw new ResponseStatusException(
                    HttpStatus.CONFLICT,
                    "Raspored za ovaj semestar je već generisan.");
        }

        for (Course course : courses.values()) {
            Long subjectId = course.subject().id();
            int studentCount = curriculum.countEnrolledStudents(subjectId, jwt);
            List<Room> suitableRooms = availableRooms.stream()
                    .filter(room -> room.getCapacity() >= studentCount)
                    .toList();

            int firstNewBooking = booked.size();

            for (Type type : Type.values()) {
                var bookedWeeks = booked.stream()
                        .filter(lecture -> subjectId.equals(lecture.getSubjectId())
                                && type == lecture.getType())
                        .map(lecture -> weekStart(lecture.getStartTime().toLocalDate()))
                        .collect(Collectors.toSet());

                List<LocalDate> missingWeeks = weeks.stream()
                        .filter(week -> !bookedWeeks.contains(week))
                        .toList();

                if (missingWeeks.isEmpty()) {
                    continue;
                }

                List<Lecture> weekly = findWeeklySlot(
                        course, type, missingWeeks, from, to, suitableRooms,
                        booked, bookedExams, courses, cohorts);

                if (weekly.isEmpty()) {
                    booked.subList(firstNewBooking, booked.size()).clear();
                    unscheduled.add(course.subject().name() + " — nema termina za oba bloka.");
                    break;
                }

                booked.addAll(weekly);
            }

            created.addAll(booked.subList(firstNewBooking, booked.size()));
        }

        if (!unscheduled.isEmpty()) {
            return new ScheduleResult(0, unscheduled);
        }

        lectures.saveAll(created);
        return new ScheduleResult(created.size(), unscheduled);
    }

    private List<Lecture> findWeeklySlot(
            Course course, Type type, List<LocalDate> weeks,
            LocalDate from, LocalDate to, List<Room> rooms,
            List<Lecture> booked, List<Exam> bookedExams,
            Map<Long, Course> courses, Map<Long, Cohort> cohorts
    ) {
        List<Integer> weekdays = IntStream.range(0, 5).boxed()
                .sorted(Comparator.comparingLong(offset -> booked.stream()
                        .filter(lecture -> lecture.getStartTime().getDayOfWeek().getValue() == offset + 1)
                        .filter(lecture -> sameProfessor(course, courses.get(lecture.getSubjectId())))
                        .count()))
                .toList();

        for (int offset : weekdays) {
            List<LocalDate> days = weeks.stream()
                    .map(monday -> monday.plusDays(offset))
                    .toList();

            if (days.stream().anyMatch(day -> day.isBefore(from) || day.isAfter(to)
                    || booked.stream()
                    .filter(lecture -> day.equals(lecture.getStartTime().toLocalDate()))
                    .filter(lecture -> course.cohort().equals(cohorts.get(lecture.getSubjectId())))
                    .limit(2)
                    .count() == 2)) {
                continue;
            }

            for (int minute = 7 * 60; minute + 90 <= 21 * 60; minute += 45) {
                for (Room room : rooms) {
                    List<Lecture> weekly = new ArrayList<>();

                    for (LocalDate day : days) {
                        LocalDateTime start = day.atStartOfDay().plusMinutes(minute);
                        LocalDateTime end = start.plusMinutes(90);

                        boolean lectureConflict = booked.stream().anyMatch(lecture ->
                                overlaps(lecture, start, end)
                                        && (room.getId().equals(lecture.getRoom().getId())
                                        || course.cohort().equals(cohorts.get(lecture.getSubjectId()))
                                        || sameProfessor(course, courses.get(lecture.getSubjectId()))));

                        boolean examConflict = bookedExams.stream().anyMatch(exam ->
                                overlaps(exam, start, end)
                                        && (room.getId().equals(exam.getRoom().getId())
                                        || course.professorId().equals(exam.getTeachingStaffId())));

                        if (lectureConflict || examConflict) {
                            weekly.clear();
                            break;
                        }

                        Lecture lecture = new Lecture();
                        lecture.setSubjectId(course.subject().id());
                        lecture.setType(type);
                        lecture.setRoom(room);
                        lecture.setStartTime(start);
                        lecture.setEndTime(end);
                        weekly.add(lecture);
                    }

                    if (!weekly.isEmpty()) {
                        return weekly;
                    }
                }
            }
        }

        return List.of();
    }

    private LocalDate weekStart(LocalDate date) {
        return date.with(TemporalAdjusters.previousOrSame(DayOfWeek.MONDAY));
    }

    private boolean sameProfessor(Course course, Course other) {
        return other != null && course.professorId().equals(other.professorId());
    }

    private boolean overlaps(ScheduledItem item, LocalDateTime start, LocalDateTime end) {
        return item.getStartTime().isBefore(end) && item.getEndTime().isAfter(start);
    }

    private record Cohort(Long programId, Integer studyYear) {}

    private record Course(CurriculumClient.Subject subject, Cohort cohort, Long professorId) {}

    public record ScheduleResult(int created, List<String> unscheduled) {}
}