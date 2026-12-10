package com.fin.tiseo.scheduling_service.service;

import com.fin.tiseo.scheduling_service.entity.Exam;
import com.fin.tiseo.scheduling_service.entity.Lecture;
import com.fin.tiseo.scheduling_service.entity.Room;
import com.fin.tiseo.scheduling_service.entity.ScheduledItem;
import com.fin.tiseo.scheduling_service.repository.ExamRepository;
import com.fin.tiseo.scheduling_service.repository.LectureRepository;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import lombok.RequiredArgsConstructor;
import org.springframework.security.oauth2.jwt.Jwt;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Isolation;
import org.springframework.transaction.annotation.Transactional;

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
        List<Exam> bookedExams =
                exams.findByStartTimeLessThanAndEndTimeGreaterThan(end, start);
        List<Room> availableRooms = rooms.findAll();
        List<Lecture> created = new ArrayList<>();
        List<String> unscheduled = new ArrayList<>();
        Map<Long, Course> courses = new LinkedHashMap<>();

        for (var program : curriculum.findPrograms(jwt)) {
            for (var subject : curriculum.findSubjects(program.id(), jwt)) {
                if (!semester.equals(subject.semester())) {
                    continue;
                }

                var professors = curriculum.findAssignments(subject.id(), jwt).stream()
                        .filter(assignment -> "PROF".equals(assignment.role()))
                        .toList();

                if (professors.size() == 1) {
                    courses.put(subject.id(), new Course(
                            program.id(), subject, professors.getFirst().teachingStaffId()));
                } else {
                    unscheduled.add(subject.name() + " — predmet mora imati jednog profesora.");
                }
            }
        }

        for (Course course : courses.values()) {
            Long subjectId = course.subject().id();
            if (booked.stream().anyMatch(lecture -> subjectId.equals(lecture.getSubjectId()))) {
                continue;
            }

            int studentCount = curriculum.countEnrolledStudents(subjectId, jwt);
            List<Room> suitableRooms = availableRooms.stream()
                    .filter(room -> room.getCapacity() >= studentCount)
                    .toList();
            List<Lecture> weekly = findWeeklySlot(
                    course, from, to, suitableRooms, booked, bookedExams, courses);

            if (weekly.isEmpty()) {
                unscheduled.add(course.subject().name() + " — nema slobodnog termina.");
            } else {
                created.addAll(weekly);
                booked.addAll(weekly);
            }
        }

        lectures.saveAll(created);
        return new ScheduleResult(created.size(), unscheduled);
    }

    private List<Lecture> findWeeklySlot(
            Course course, LocalDate from, LocalDate to, List<Room> rooms,
            List<Lecture> booked, List<Exam> bookedExams, Map<Long, Course> courses
    ) {
        for (int offset = 0; offset < 7; offset++) {
            LocalDate firstDay = from.plusDays(offset);
            if (firstDay.isAfter(to) || firstDay.getDayOfWeek().getValue() > 5) {
                continue;
            }

            for (int minute = 7 * 60; minute + 90 <= 21 * 60; minute += 45) {
                for (Room room : rooms) {
                    List<Lecture> weekly = new ArrayList<>();

                    for (LocalDate day = firstDay; !day.isAfter(to); day = day.plusWeeks(1)) {
                        LocalDateTime start = day.atStartOfDay().plusMinutes(minute);
                        LocalDateTime end = start.plusMinutes(90);

                        boolean lectureConflict = booked.stream().anyMatch(lecture ->
                                overlaps(lecture, start, end)
                                        && (room.getId().equals(lecture.getRoom().getId())
                                        || sharesProfessorOrCohort(course, courses.get(lecture.getSubjectId()))));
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

    private boolean sharesProfessorOrCohort(Course course, Course other) {
        return other != null
                && (course.professorId().equals(other.professorId())
                || (course.programId().equals(other.programId())
                && course.subject().studyYear().equals(other.subject().studyYear())));
    }

    private boolean overlaps(ScheduledItem item, LocalDateTime start, LocalDateTime end) {
        return item.getStartTime().isBefore(end) && item.getEndTime().isAfter(start);
    }

    private record Course(Long programId, CurriculumClient.Subject subject, Long professorId) {}

    public record ScheduleResult(int created, List<String> unscheduled) {}
}