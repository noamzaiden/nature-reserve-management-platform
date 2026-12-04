package com.noam.reserve.demo;

import com.noam.reserve.events.Event;
import com.noam.reserve.events.EventLog;
import com.noam.reserve.events.EventLogRepository;
import com.noam.reserve.events.EventOrigin;
import com.noam.reserve.events.EventPriority;
import com.noam.reserve.events.EventRepository;
import com.noam.reserve.events.EventStatus;
import com.noam.reserve.events.EventType;
import com.noam.reserve.rangers.Ranger;
import com.noam.reserve.rangers.RangerRepository;
import com.noam.reserve.rangers.RangerStatus;
import com.noam.reserve.requests.ReserveCreationRequest;
import com.noam.reserve.requests.ReserveCreationRequestRepository;
import com.noam.reserve.reserves.Area;
import com.noam.reserve.reserves.Reserve;
import com.noam.reserve.reserves.ReservePoi;
import com.noam.reserve.reserves.ReservePoiRepository;
import com.noam.reserve.reserves.ReservePoiService;
import com.noam.reserve.reserves.ReservePoiType;
import com.noam.reserve.reserves.ReservePoiTypeRepository;
import com.noam.reserve.reserves.ReserveRepository;
import com.noam.reserve.users.User;
import com.noam.reserve.users.UserRepository;
import com.noam.reserve.users.UserRole;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.boot.ApplicationArguments;
import org.springframework.boot.ApplicationRunner;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.core.annotation.Order;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Component;
import org.springframework.transaction.annotation.Transactional;

import java.sql.Timestamp;
import java.time.Instant;
import java.time.temporal.ChronoUnit;
import java.util.List;

// Fills an empty system with realistic sample data, so the dashboards and the app can be explored right away
@Component
@Order(20)
@ConditionalOnProperty(name = "app.demo-data.enabled", havingValue = "true")
public class DemoDataSeeder implements ApplicationRunner {

    private static final Logger log = LoggerFactory.getLogger(DemoDataSeeder.class);
    private static final String MAYA_EMAIL = "maya.levi@reserve.local";
    private static final String DANIEL_EMAIL = "daniel.cohen@reserve.local";
    private static final String NOA_EMAIL = "noa.bendavid@reserve.local";

    private final UserRepository userRepository;
    private final ReserveRepository reserveRepository;
    private final EventRepository eventRepository;
    private final EventLogRepository eventLogRepository;
    private final ReservePoiService reservePoiService;
    private final ReservePoiTypeRepository reservePoiTypeRepository;
    private final ReservePoiRepository reservePoiRepository;
    private final ReserveCreationRequestRepository reserveCreationRequestRepository;
    private final RangerRepository rangerRepository;
    private final PasswordEncoder passwordEncoder;
    private final JdbcTemplate jdbcTemplate;
    private final String demoPassword;
    private Instant now;

    public DemoDataSeeder(UserRepository userRepository, ReserveRepository reserveRepository,
                          EventRepository eventRepository, EventLogRepository eventLogRepository,
                          ReservePoiService reservePoiService, ReservePoiTypeRepository reservePoiTypeRepository,
                          ReservePoiRepository reservePoiRepository,
                          ReserveCreationRequestRepository reserveCreationRequestRepository,
                          RangerRepository rangerRepository, PasswordEncoder passwordEncoder, JdbcTemplate jdbcTemplate,
                          @Value("${app.demo-data.password:ReserveDemo2026!}") String demoPassword) {
        this.userRepository = userRepository;
        this.reserveRepository = reserveRepository;
        this.eventRepository = eventRepository;
        this.eventLogRepository = eventLogRepository;
        this.reservePoiService = reservePoiService;
        this.reservePoiTypeRepository = reservePoiTypeRepository;
        this.reservePoiRepository = reservePoiRepository;
        this.reserveCreationRequestRepository = reserveCreationRequestRepository;
        this.rangerRepository = rangerRepository;
        this.passwordEncoder = passwordEncoder;
        this.jdbcTemplate = jdbcTemplate;
        this.demoPassword = demoPassword;
    }

    @Override
    @Transactional
    public void run(ApplicationArguments args) {
        now = Instant.now();
        if (!userRepository.existsByEmailIgnoreCase(MAYA_EMAIL)) {
            seedManagersAndReserves();
        }

        // separate steps, so databases loaded by earlier versions get the newer data too
        seedRangersIfMissing();
        seedRangerAccountsIfMissing();
    }

    private void seedManagersAndReserves() {
        User maya = createManager("Maya Levi", MAYA_EMAIL);
        User daniel = createManager("Daniel Cohen", DANIEL_EMAIL);
        User noa = createManager("Noa Ben-David", NOA_EMAIL);

        Reserve carmel = assign("Mount Carmel Nature Reserve", maya);
        Reserve haiBarCarmel = assign("Hai-Bar Carmel Nature Reserve", maya);
        Reserve einGedi = assign("Ein Gedi Nature Reserve", daniel);
        Reserve ramon = assign("Makhtesh Ramon Nature Reserve", daniel);

        seedCarmel(carmel, maya);
        seedHaiBarCarmel(haiBarCarmel, maya);
        seedEinGedi(einGedi, daniel);
        seedRamon(ramon, daniel);
        createRequest(noa, "Tel Dan Nature Reserve",
                "I lead the volunteer ranger team at Tel Dan and can take over daily hazard reporting.", 180);

        log.info("Demo data loaded. Manager accounts use the password from app.demo-data.password.");
    }

    private void seedRangersIfMissing() {
        Reserve carmel = reserveRepository.findByNameIgnoreCase("Mount Carmel Nature Reserve").orElse(null);
        if (carmel == null || carmel.getManager() == null || rangerRepository.existsByReserveId(carmel.getId())) {
            return;
        }
        Reserve haiBarCarmel = reserveRepository.findByNameIgnoreCase("Hai-Bar Carmel Nature Reserve").orElseThrow();
        Reserve einGedi = reserveRepository.findByNameIgnoreCase("Ein Gedi Nature Reserve").orElseThrow();
        Reserve ramon = reserveRepository.findByNameIgnoreCase("Makhtesh Ramon Nature Reserve").orElseThrow();

        Ranger yossi = ranger(carmel, "Yossi Mizrahi", "0500000101", "Fire team lead", RangerStatus.ON_ASSIGNMENT, 110);
        ranger(carmel, "Dana Peretz", "0500000102", null, RangerStatus.AVAILABLE, 45);
        ranger(carmel, "Amir Haddad", "0500000103", "Fixing the fence at the north gate", RangerStatus.BUSY, 70);
        ranger(carmel, "Lior Ben-Ami", "0500000104", "Night shift this week", RangerStatus.OFF_DUTY, 600);
        ranger(haiBarCarmel, "Shira Katz", "0500000105", "Certified for wildlife handling", RangerStatus.AVAILABLE, 90);
        Ranger eitan = ranger(einGedi, "Eitan Golan", "0500000106", "Paramedic", RangerStatus.ON_ASSIGNMENT, 12);
        ranger(einGedi, "Rotem Levi", "0500000107", null, RangerStatus.AVAILABLE, 30);
        ranger(ramon, "Omri Shapira", "0500000108", null, RangerStatus.OFF_DUTY, 900);

        assignOpenEvent(carmel, EventType.FIRE, yossi, 100);
        assignOpenEvent(einGedi, EventType.MEDICAL, eitan, 12);
        log.info("Demo rangers loaded.");
    }

    // the rangers who use the app sign in with their own email and the demo password
    private void seedRangerAccountsIfMissing() {
        Reserve carmel = reserveRepository.findByNameIgnoreCase("Mount Carmel Nature Reserve").orElse(null);
        if (carmel == null) {
            return;
        }
        Ranger dana = findRanger(carmel, "Dana Peretz");
        if (dana == null || dana.hasAppAccount()) {
            return;
        }
        Reserve haiBarCarmel = reserveRepository.findByNameIgnoreCase("Hai-Bar Carmel Nature Reserve").orElseThrow();
        Reserve einGedi = reserveRepository.findByNameIgnoreCase("Ein Gedi Nature Reserve").orElseThrow();

        createAccount(dana, "dana.peretz@reserve.local");
        createAccount(findRanger(carmel, "Yossi Mizrahi"), "yossi.mizrahi@reserve.local");
        createAccount(findRanger(haiBarCarmel, "Shira Katz"), "shira.katz@reserve.local");
        createAccount(findRanger(einGedi, "Eitan Golan"), "eitan.golan@reserve.local");
        log.info("Demo ranger accounts loaded. Rangers sign in to the app with the demo password.");
    }

    // Reserve content
    private void seedCarmel(Reserve reserve, User manager) {
        managerEvent(reserve, manager, EventType.FIRE, EventPriority.HIGH, EventStatus.IN_PROGRESS, true,
                "Smoke reported near the northern ridge trail. Fire crews are on site.", 0.78, 0.42, 120);
        managerEvent(reserve, manager, EventType.BLOCKAGE, EventPriority.MEDIUM, EventStatus.OPEN, true,
                "Fallen pine tree blocking the main hiking path.", 0.62, 0.30, 130);
        travelerReport(reserve, EventType.ROCKFALL, "Yael",
                "Loose rocks on the switchbacks below the lookout.", 0.55, 0.58, 35);
        travelerReport(reserve, EventType.WILDLIFE, "Omer",
                "Injured bird close to the water point.", 0.47, 0.52, 24);
        managerEvent(reserve, manager, EventType.DAMAGED_FACILITY, EventPriority.LOW, EventStatus.CLOSED, false,
                "Broken bench at the picnic grove. Replaced.", 0.40, 0.48, 2 * 24 * 60);

        poi(reserve, "Entrance", "Main entrance", "Open 8:00 to 17:00. Tickets at the gate.", 0.35, 0.45);
        poi(reserve, "Parking", "Visitor parking", "Free parking for 120 cars.", 0.33, 0.43);
        poi(reserve, "Water Point", "Spring water point", "Drinking water all year.", 0.48, 0.51);
        poi(reserve, "Toilet", "Restrooms", null, 0.36, 0.47);
        poi(reserve, "Viewpoint", "Ridge viewpoint", "Views over the Haifa bay.", 0.80, 0.60);
        poi(reserve, "First Aid", "First aid station", "Staffed on weekends and holidays.", 0.37, 0.46);
        poi(reserve, "Picnic Area", "Pine picnic grove", null, 0.41, 0.49);
    }

    private void seedHaiBarCarmel(Reserve reserve, User manager) {
        managerEvent(reserve, manager, EventType.DAMAGED_FACILITY, EventPriority.MEDIUM, EventStatus.OPEN, false,
                "Perimeter fence needs repair near the wildlife enclosure.", 0.60, 0.55, 300);
        managerEvent(reserve, manager, EventType.WILDLIFE, EventPriority.LOW, EventStatus.OPEN, true,
                "Deer often cross the access road at dusk. Drive slowly.", 0.30, 0.40, 26 * 60);

        poi(reserve, "Entrance", "Hai-Bar gate", "Guided tours leave every hour.", 0.30, 0.42);
        poi(reserve, "Parking", "Parking lot", null, 0.28, 0.40);
        poi(reserve, "Toilet", "Restrooms", null, 0.32, 0.44);
        poi(reserve, "Viewpoint", "Enclosure lookout", "Best at early morning.", 0.55, 0.60);
    }

    private void seedEinGedi(Reserve reserve, User manager) {
        managerEvent(reserve, manager, EventType.FLOOD, EventPriority.HIGH, EventStatus.OPEN, true,
                "Flash flood warning for Nahal David. The canyon trail is closed until further notice.", 0.52, 0.48, 50);
        managerEvent(reserve, manager, EventType.MEDICAL, EventPriority.MEDIUM, EventStatus.IN_PROGRESS, false,
                "Hiker with heat exhaustion at the upper spring. Rangers responding.", 0.58, 0.44, 15);
        travelerReport(reserve, EventType.POLLUTION, "Tamar",
                "Plastic waste left near the David waterfall.", 0.54, 0.46, 90);

        poi(reserve, "Entrance", "Nahal David entrance", "Last entry two hours before closing.", 0.50, 0.52);
        poi(reserve, "Parking", "Lower parking", null, 0.49, 0.54);
        poi(reserve, "Water Point", "Water fountain", "Carry at least 3 liters per person in summer.", 0.51, 0.51);
        poi(reserve, "Toilet", "Restrooms", null, 0.50, 0.53);
        poi(reserve, "Viewpoint", "David waterfall", null, 0.55, 0.47);
        poi(reserve, "First Aid", "Ranger first aid post", null, 0.50, 0.50);
    }

    private void seedRamon(Reserve reserve, User manager) {
        managerEvent(reserve, manager, EventType.BLOCKAGE, EventPriority.LOW, EventStatus.OPEN, true,
                "Camel lookout parking is closed for maintenance. Use the visitor center lot.", 0.82, 0.40, 10 * 60);
        travelerReport(reserve, EventType.OTHER, "Itai",
                "Trail marker missing at the Ardon junction.", 0.45, 0.62, 5 * 60);

        poi(reserve, "Information Desk", "Visitor center", "Maps, permits, and weather updates.", 0.85, 0.38);
        poi(reserve, "Parking", "Visitor center parking", null, 0.86, 0.37);
        poi(reserve, "Viewpoint", "Crater rim promenade", null, 0.84, 0.42);
        poi(reserve, "Water Point", "Ein Saharonim water point", "Seasonal. Check before you go.", 0.40, 0.70);
    }

    // Helper methods
    private Ranger ranger(Reserve reserve, String fullName, String phone, String notes, RangerStatus status,
                          long statusAgeMinutes) {
        Ranger ranger = rangerRepository.saveAndFlush(new Ranger(reserve, fullName, phone, notes, status));
        jdbcTemplate.update("UPDATE rangers SET status_updated_at = ? WHERE id = ?",
                Timestamp.from(minutesAgo(statusAgeMinutes)), ranger.getId());
        return ranger;
    }

    private Ranger findRanger(Reserve reserve, String fullName) {
        return rangerRepository.findByReserveIdInOrderByFullNameAsc(List.of(reserve.getId())).stream()
                .filter(ranger -> ranger.getFullName().equals(fullName))
                .findFirst()
                .orElse(null);
    }

    private void createAccount(Ranger ranger, String email) {
        if (ranger == null || ranger.hasAppAccount() || userRepository.existsByEmailIgnoreCase(email)) {
            return;
        }
        User account = new User();
        account.setName(ranger.getFullName());
        account.setEmail(email);
        account.setPasswordHash(passwordEncoder.encode(demoPassword));
        account.setRole(UserRole.RANGER);
        ranger.setUser(userRepository.save(account));
    }

    // set through SQL so the event's own timestamps stay as they are
    private void assignOpenEvent(Reserve reserve, EventType type, Ranger ranger, long ageMinutes) {
        eventRepository.findByReserveId(reserve.getId()).stream()
                .filter(event -> event.getType() == type && event.getStatus() != EventStatus.CLOSED)
                .findFirst()
                .ifPresent(event -> {
                    Timestamp offeredAt = Timestamp.from(minutesAgo(ageMinutes));
                    Long assignmentId = jdbcTemplate.queryForObject(
                            "INSERT INTO event_assignments (event_id, ranger_id, status, assigned_by_user_id, offered_at, responded_at) "
                                    + "VALUES (?, ?, 'ACCEPTED', ?, ?, ?) RETURNING id",
                            Long.class, event.getId(), ranger.getId(), reserve.getManager().getId(), offeredAt, offeredAt);
                    jdbcTemplate.update("UPDATE events SET current_assignment_id = ? WHERE id = ?", assignmentId, event.getId());
                    addLog(event, "ASSIGNMENT_OFFERED", ranger.getFullName(), reserve.getManager(), minutesAgo(ageMinutes));
                    addLog(event, "ASSIGNMENT_ACCEPTED", ranger.getFullName(), reserve.getManager(), minutesAgo(ageMinutes).plusSeconds(30));
                });
    }

    private User createManager(String name, String email) {
        User user = new User();
        user.setName(name);
        user.setEmail(email);
        user.setPasswordHash(passwordEncoder.encode(demoPassword));
        user.setRole(UserRole.MANAGER);
        return userRepository.save(user);
    }

    private Reserve assign(String reserveName, User manager) {
        Reserve reserve = reserveRepository.findByNameIgnoreCase(reserveName)
                .orElseThrow(() -> new IllegalStateException("Demo reserve missing from the catalog: " + reserveName));
        reserve.setManager(manager);
        reservePoiService.ensureDefaultTypes(reserve);
        return reserveRepository.save(reserve);
    }

    private void managerEvent(Reserve reserve, User manager, EventType type, EventPriority priority, EventStatus status,
                              boolean published, String description, double latFraction, double lngFraction,
                              long ageMinutes) {
        Event event = newEvent(reserve, type, priority, status, description, latFraction, lngFraction);
        event.setPublishedToTravelers(published);
        Event saved = eventRepository.saveAndFlush(event);

        Instant createdAt = minutesAgo(ageMinutes);
        Instant updatedAt = minutesAgo(Math.max(1, ageMinutes / 2));
        backdate(saved, createdAt, status == EventStatus.OPEN && !published ? createdAt : updatedAt);

        addLog(saved, "EVENT_CREATED", description, manager, createdAt);
        if (published) {
            addLog(saved, "PUBLISH_STATE_UPDATED", "Published to travelers", manager, createdAt.plusSeconds(60));
        }
        if (status != EventStatus.OPEN) {
            addLog(saved, "STATUS_UPDATED", "OPEN to " + status.name(), manager, updatedAt);
        }
    }

    private void travelerReport(Reserve reserve, EventType type, String reporterName, String description,
                                double latFraction, double lngFraction, long ageMinutes) {
        Event event = newEvent(reserve, type, EventPriority.LOW, EventStatus.OPEN, description, latFraction, lngFraction);
        event.setOrigin(EventOrigin.TRAVELER_REPORT);
        event.setReporterName(reporterName);
        Event saved = eventRepository.saveAndFlush(event);

        Instant createdAt = minutesAgo(ageMinutes);
        backdate(saved, createdAt, createdAt);
        addLog(saved, "TRAVELER_REPORT_CREATED", description, null, createdAt);
    }

    private Event newEvent(Reserve reserve, EventType type, EventPriority priority, EventStatus status,
                           String description, double latFraction, double lngFraction) {
        Area area = reserve.getArea();
        Event event = new Event(reserve, priority, status, type, description,
                lerp(area.getMinLatitude(), area.getMaxLatitude(), latFraction),
                lerp(area.getMinLongitude(), area.getMaxLongitude(), lngFraction));
        if (status == EventStatus.CLOSED) {
            event.setClosedAt(now);
        }
        return event;
    }

    private void poi(Reserve reserve, String typeName, String name, String description,
                     double latFraction, double lngFraction) {
        ReservePoiType type = reservePoiTypeRepository.findByReserveIdAndNameIgnoreCase(reserve.getId(), typeName)
                .orElseThrow(() -> new IllegalStateException("Missing default POI type: " + typeName));
        Area area = reserve.getArea();
        reservePoiRepository.save(new ReservePoi(reserve, type, name, description,
                lerp(area.getMinLatitude(), area.getMaxLatitude(), latFraction),
                lerp(area.getMinLongitude(), area.getMaxLongitude(), lngFraction)));
    }

    private void createRequest(User manager, String reserveName, String message, long ageMinutes) {
        ReserveCreationRequest request = new ReserveCreationRequest();
        request.setRequestedReserveName(reserveName);
        request.setRequestMessage(message);
        request.setRequestedBy(manager);
        ReserveCreationRequest saved = reserveCreationRequestRepository.saveAndFlush(request);
        jdbcTemplate.update("UPDATE reserve_creation_requests SET created_at = ? WHERE id = ?",
                Timestamp.from(minutesAgo(ageMinutes)), saved.getId());
    }

    private void addLog(Event event, String action, String note, User actor, Instant createdAt) {
        EventLog entry = eventLogRepository.saveAndFlush(new EventLog(event, action, note, actor));
        jdbcTemplate.update("UPDATE event_logs SET created_at = ? WHERE id = ?", Timestamp.from(createdAt), entry.getId());
    }

    // creation timestamps are set by Hibernate, so sample ages are applied afterwards
    private void backdate(Event event, Instant createdAt, Instant updatedAt) {
        Instant closedAt = event.getStatus() == EventStatus.CLOSED ? updatedAt : null;
        jdbcTemplate.update("UPDATE events SET created_at = ?, updated_at = ?, closed_at = ? WHERE id = ?",
                Timestamp.from(createdAt), Timestamp.from(updatedAt),
                closedAt == null ? null : Timestamp.from(closedAt), event.getId());
    }

    private Instant minutesAgo(long minutes) {
        return now.minus(minutes, ChronoUnit.MINUTES);
    }

    private double lerp(double min, double max, double fraction) {
        return min + (max - min) * fraction;
    }
}
