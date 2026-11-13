package com.trippact.trippact;

import com.trippact.trippact.account.AccountRole;
import com.trippact.trippact.account.AccountService.UserView;
import com.trippact.trippact.account.AppUser;
import com.trippact.trippact.account.UserRepository;
import com.trippact.trippact.itinerary.ItineraryItem;
import com.trippact.trippact.itinerary.ItineraryRepository;
import com.trippact.trippact.models.Room;
import com.trippact.trippact.models.RoomRepository;
import com.trippact.trippact.voting.Vote;
import com.trippact.trippact.voting.VoteRepository;
import com.trippact.trippact.voting.VotingService;
import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.mock.web.MockHttpSession;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.request.MockHttpServletRequestBuilder;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.flash;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.redirectedUrl;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

@SpringBootTest
@AutoConfigureMockMvc
@ActiveProfiles("test")
class VotingIntegrationTests extends DatabaseTestSupport {
    private static final String PASSWORD = "Password123!";
    private static final long MISSING_ID = 999_999_999L;
    @Autowired MockMvc mvc;
    @Autowired UserRepository users;
    @Autowired RoomRepository rooms;
    @Autowired ItineraryRepository activities;
    @Autowired VoteRepository votes;
    @Autowired VotingService voting;
    @Autowired PasswordEncoder passwords;

    private AppUser organizer;
    private AppUser member;
    private AppUser outsider;
    private Room room;
    private ItineraryItem aquarium;
    private ItineraryItem hike;

    // All test classes share one in-memory database, so start clean and leave nothing behind.
    @BeforeEach
    void createTrip() {
        clearData();
        organizer = addUser("organizer@example.com");
        member = addUser("member@example.com");
        outsider = addUser("outsider@example.com");
        room = addRoom(organizer, member);
        aquarium = addActivity(room, organizer, "Visit the aquarium");
        hike = addActivity(room, member, "Hike the trail");
    }

    @AfterEach
    void clearData() {
        votes.deleteAllInBatch();
        activities.deleteAllInBatch();
        rooms.deleteAllInBatch();
        users.deleteAllInBatch();
    }

    @Test
    void membersCanVoteAndUnvoteAndTotalsFollow() throws Exception {
        var organizerSession = login(organizer);
        var memberSession = login(member);

        mvc.perform(formPost(voteUrl(aquarium), organizerSession))
                .andExpect(redirectedUrl(itineraryTab()))
                .andExpect(flash().attribute("success", "Your vote was added."));
        mvc.perform(formPost(voteUrl(aquarium), memberSession))
                .andExpect(flash().attribute("success", "Your vote was added."));
        mvc.perform(formPost(voteUrl(hike), memberSession))
                .andExpect(flash().attribute("success", "Your vote was added."));

        var memberSummary = voting.summaryFor(room.getId(), viewOf(member));
        assertThat(memberSummary.count(aquarium.getId())).isEqualTo(2);
        assertThat(memberSummary.count(hike.getId())).isEqualTo(1);
        assertThat(memberSummary.hasVoted(aquarium.getId())).isTrue();
        assertThat(memberSummary.hasVoted(hike.getId())).isTrue();
        assertThat(voting.summaryFor(room.getId(), viewOf(organizer)).hasVoted(hike.getId())).isFalse();

        mvc.perform(formPost(unvoteUrl(aquarium), memberSession))
                .andExpect(redirectedUrl(itineraryTab()))
                .andExpect(flash().attribute("success", "Your vote was removed."));

        var afterUnvote = voting.summaryFor(room.getId(), viewOf(member));
        assertThat(afterUnvote.count(aquarium.getId())).isEqualTo(1);
        assertThat(afterUnvote.hasVoted(aquarium.getId())).isFalse();
        assertThat(afterUnvote.hasVoted(hike.getId())).isTrue();
    }

    @Test
    void secondVoteFromSameUserIsRejectedAndNotCounted() throws Exception {
        var session = login(member);
        mvc.perform(formPost(voteUrl(aquarium), session))
                .andExpect(flash().attribute("success", "Your vote was added."));
        mvc.perform(formPost(voteUrl(aquarium), session))
                .andExpect(redirectedUrl(itineraryTab()))
                .andExpect(flash().attribute("error", "You have already voted for this activity."));

        assertThat(votes.countByItineraryItemId(aquarium.getId())).isEqualTo(1);
        assertThat(voting.summaryFor(room.getId(), viewOf(member)).count(aquarium.getId())).isEqualTo(1);
    }

    @Test
    void databaseRejectsDuplicateVoteRows() {
        votes.saveAndFlush(new Vote(aquarium.getId(), member.getId()));
        assertThatThrownBy(() -> votes.saveAndFlush(new Vote(aquarium.getId(), member.getId())))
                .isInstanceOf(DataIntegrityViolationException.class);
        assertThat(votes.count()).isEqualTo(1);
    }

    @Test
    void unvoteWithoutAVoteIsRejectedAndLeavesOtherVotesAlone() throws Exception {
        votes.save(new Vote(aquarium.getId(), organizer.getId()));
        mvc.perform(formPost(unvoteUrl(aquarium), login(member)))
                .andExpect(redirectedUrl(itineraryTab()))
                .andExpect(flash().attribute("error", "You have not voted for this activity."));
        assertThat(votes.countByItineraryItemId(aquarium.getId())).isEqualTo(1);
    }

    @Test
    void nonMembersCannotVoteOrUnvote() throws Exception {
        votes.save(new Vote(aquarium.getId(), member.getId()));
        var session = login(outsider);
        mvc.perform(formPost(voteUrl(aquarium), session)).andExpect(status().isForbidden());
        mvc.perform(formPost(unvoteUrl(aquarium), session)).andExpect(status().isForbidden());
        assertThat(votes.findAll()).extracting(Vote::getUserId).containsExactly(member.getId());
    }

    @Test
    void activityMustBelongToTheRoomInTheUrl() throws Exception {
        // The member belongs to both rooms but names the wrong room for the activity.
        var secondRoom = addRoom(organizer, member);
        var museum = addActivity(secondRoom, organizer, "Museum");
        mvc.perform(formPost(activityUrl(room.getId(), museum.getId(), "vote"), login(member)))
                .andExpect(status().isNotFound());

        // An outsider cannot reach another room's activity through a room they do belong to.
        var outsidersRoom = addRoom(outsider);
        var outsiderSession = login(outsider);
        mvc.perform(formPost(activityUrl(outsidersRoom.getId(), aquarium.getId(), "vote"), outsiderSession))
                .andExpect(status().isNotFound());
        mvc.perform(formPost(activityUrl(outsidersRoom.getId(), aquarium.getId(), "unvote"), outsiderSession))
                .andExpect(status().isNotFound());

        assertThat(votes.count()).isZero();
    }

    @Test
    void unknownRoomOrActivityIsNotFound() throws Exception {
        var session = login(member);
        mvc.perform(formPost(activityUrl(MISSING_ID, aquarium.getId(), "vote"), session))
                .andExpect(status().isNotFound());
        mvc.perform(formPost(activityUrl(room.getId(), MISSING_ID, "vote"), session))
                .andExpect(status().isNotFound());
        mvc.perform(formPost(activityUrl(room.getId(), MISSING_ID, "unvote"), session))
                .andExpect(status().isNotFound());
        assertThat(votes.count()).isZero();
    }

    @Test
    void votingRequiresLoginAndTheSessionsCsrfToken() throws Exception {
        mvc.perform(post(voteUrl(aquarium))).andExpect(redirectedUrl("/login"));
        mvc.perform(post(unvoteUrl(aquarium))).andExpect(redirectedUrl("/login"));

        var session = login(member);
        mvc.perform(post(voteUrl(aquarium)).session(session)).andExpect(status().isForbidden());
        mvc.perform(post(voteUrl(aquarium)).session(session).param("_csrf", "wrong-token"))
                .andExpect(status().isForbidden());
        mvc.perform(post(unvoteUrl(aquarium)).session(session)).andExpect(status().isForbidden());

        assertThat(votes.count()).isZero();
    }

    @Test
    void deletingAnActivityDeletesOnlyItsVotes() {
        var museum = addActivity(room, organizer, "Museum");
        votes.save(new Vote(aquarium.getId(), organizer.getId()));
        votes.save(new Vote(aquarium.getId(), member.getId()));
        votes.save(new Vote(hike.getId(), member.getId()));
        votes.save(new Vote(museum.getId(), member.getId()));

        // Both a normal delete and a bulk delete must remove the activity's votes.
        activities.deleteById(aquarium.getId());
        activities.deleteAllByIdInBatch(List.of(museum.getId()));

        assertThat(votes.findAll()).extracting(Vote::getItineraryItemId).containsExactly(hike.getId());
    }

    @Test
    void deletingAUserDeletesTheirVotes() {
        votes.save(new Vote(aquarium.getId(), organizer.getId()));
        votes.save(new Vote(aquarium.getId(), member.getId()));
        users.deleteById(member.getId());
        assertThat(votes.findAll()).extracting(Vote::getUserId).containsExactly(organizer.getId());
    }

    @Test
    void voteSummaryOnlyCountsThisRoomsActivities() {
        var outsidersRoom = addRoom(outsider);
        var museum = addActivity(outsidersRoom, outsider, "Museum");
        votes.save(new Vote(museum.getId(), outsider.getId()));
        votes.save(new Vote(aquarium.getId(), member.getId()));

        var summary = voting.summaryFor(room.getId(), viewOf(member));
        assertThat(summary.totals()).isEqualTo(Map.of(aquarium.getId(), 1L));
        assertThat(summary.count(hike.getId())).isZero();
        assertThat(summary.votedActivityIds()).containsExactly(aquarium.getId());
        assertThat(voting.summaryFor(room.getId(), viewOf(outsider)).votedActivityIds()).isEmpty();
    }

    private String voteUrl(ItineraryItem activity) {
        return activityUrl(activity.getRoomId(), activity.getId(), "vote");
    }

    private String unvoteUrl(ItineraryItem activity) {
        return activityUrl(activity.getRoomId(), activity.getId(), "unvote");
    }

    private String activityUrl(long roomId, long activityId, String action) {
        return "/rooms/" + roomId + "/itinerary/" + activityId + "/" + action;
    }

    private String itineraryTab() {
        return "/rooms/" + room.getId() + "#itinerary-panel";
    }

    private AppUser addUser(String email) {
        return users.save(new AppUser(email.substring(0, email.indexOf('@')), email,
                passwords.encode(PASSWORD), AccountRole.USER));
    }

    private Room addRoom(AppUser owner, AppUser... otherMembers) {
        var emails = new ArrayList<>(List.of(owner.getEmail()));
        for (var other : otherMembers) {
            emails.add(other.getEmail());
        }
        return rooms.save(new Room(owner.getId(), "Road trip", "Tofino", "code" + emails.size(), emails));
    }

    private ItineraryItem addActivity(Room inRoom, AppUser proposer, String title) {
        return activities.save(new ItineraryItem(inRoom.getId(), proposer.getId(), title, "Details",
                LocalDateTime.of(2026, 11, 21, 10, 0), false));
    }

    private UserView viewOf(AppUser account) {
        return new UserView(account.getId(), account.getDisplayName(), account.getEmail(), account.getRole());
    }

    private MockHttpSession login(AppUser account) throws Exception {
        var session = anonymousSession();
        mvc.perform(formPost("/login", session).param("email", account.getEmail()).param("password", PASSWORD))
                .andExpect(redirectedUrl("/dashboard"));
        // Logging in clears the CSRF token; the next page view issues a fresh one.
        mvc.perform(get("/dashboard").session(session)).andExpect(status().isOk());
        return session;
    }

    private MockHttpSession anonymousSession() throws Exception {
        var result = mvc.perform(get("/login")).andExpect(status().isOk()).andReturn();
        return (MockHttpSession) result.getRequest().getSession(false);
    }

    private MockHttpServletRequestBuilder formPost(String path, MockHttpSession session) {
        return post(path).session(session).param("_csrf", (String) session.getAttribute("csrfToken"));
    }
}
