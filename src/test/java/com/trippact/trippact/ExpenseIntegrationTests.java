package com.trippact.trippact;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.util.ArrayList;
import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Nested;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.http.HttpMethod;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.test.web.client.MockRestServiceServer;
import static org.springframework.test.web.client.match.MockRestRequestMatchers.method;
import static org.springframework.test.web.client.match.MockRestRequestMatchers.requestTo;
import static org.springframework.test.web.client.response.MockRestResponseCreators.withServerError;
import static org.springframework.test.web.client.response.MockRestResponseCreators.withSuccess;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.client.RestClient;
import org.springframework.web.server.ResponseStatusException;

import com.trippact.trippact.account.AccountRole;
import com.trippact.trippact.account.AccountService.UserView;
import com.trippact.trippact.account.AppUser;
import com.trippact.trippact.account.UserRepository;
import com.trippact.trippact.expense.Expense;
import com.trippact.trippact.expense.ExpenseClient;
import com.trippact.trippact.expense.ExpenseRepository;
import com.trippact.trippact.expense.ExpenseService;
import com.trippact.trippact.expense.ExpenseService.Settlement;
import com.trippact.trippact.models.Room;
import com.trippact.trippact.models.RoomRepository;

import jakarta.persistence.EntityManager;

@SpringBootTest
@Transactional
class ExpenseIntegrationTests extends DatabaseTestSupport{

    @Autowired
    private ExpenseService expenseService;

    @Autowired
    private ExpenseRepository expenseRepo;

    @Autowired
    private RoomRepository roomRepo;

    @Autowired
    private UserRepository userRepo;

    @Autowired
    private EntityManager entityManager;

    private AppUser ownerAccount;
    private AppUser guestAccount;
    private AppUser thirdAccount;
    private AppUser strangerAccount;

    private UserView owner;
    private UserView guest;
    private UserView stranger;

    private Room room;
    private Room otherRoom;

    @BeforeEach
    void setUp() {
        expenseRepo.deleteAll();
        roomRepo.deleteAll();
        userRepo.deleteAll();
        entityManager.flush();

        ownerAccount = saveUser("owner@example.com", "Owner");
        guestAccount = saveUser("guest@example.com", "Guest");
        thirdAccount = saveUser("third@example.com", "Third");
        strangerAccount = saveUser("stranger@example.com", "Stranger");

        owner = asView(ownerAccount);
        guest = asView(guestAccount);
        stranger = asView(strangerAccount);

        room = roomRepo.save(new Room(
                ownerAccount.getId(),
                "Paris Trip",
                "Paris",
                "paris1",
                new ArrayList<>(List.of(
                        ownerAccount.getEmail(),
                        guestAccount.getEmail(),
                        thirdAccount.getEmail()
                ))
        ));

        otherRoom = roomRepo.save(new Room(
                strangerAccount.getId(),
                "Other Trip",
                "Tokyo",
                "tokyo1",
                new ArrayList<>(List.of(strangerAccount.getEmail()))
        ));

        entityManager.flush();
        entityManager.clear();
    }

    private AppUser saveUser(String email, String displayName) {
        return userRepo.save(new AppUser(displayName, email, "hashed-password", AccountRole.USER));
    }
    private static UserView asView(AppUser user) {
        return new UserView(user.getId(), user.getDisplayName(), user.getEmail(), user.getRole());
    }

    private List<Long> everyone() {
        return List.of(ownerAccount.getId(), guestAccount.getId(), thirdAccount.getId());
    }

    private static List<String> settlementTexts(List<Settlement> settlements) {
        return settlements.stream()
                .map(s -> s.fromUserId() + "->" + s.toUserId() + ":"
                        + s.amountCad().setScale(2, RoundingMode.UNNECESSARY))
                .toList();
    }

    @Nested
    class PersistenceAndQueries {

        @Test
        void addsAndReloadsExpenseWithElementCollectionParticipants() {
            Expense created = expenseService.add(
                    guest,
                    room.getId(),
                    "  Museum Tickets  ",
                    new BigDecimal("60.00"),
                    "EUR",
                    new BigDecimal("88.50"),
                    guestAccount.getId(),
                    List.of(ownerAccount.getId(), guestAccount.getId(), guestAccount.getId())
            );

            entityManager.flush();
            entityManager.clear();

            List<Expense> stored = expenseService.listForRoom(room.getId(), owner);
            assertThat(stored).hasSize(1);

            Expense reloaded = stored.getFirst();
            assertThat(reloaded.getId()).isEqualTo(created.getId());
            assertThat(reloaded.getRoomId()).isEqualTo(room.getId());
            assertThat(reloaded.getDescription()).isEqualTo("Museum Tickets");
            assertThat(reloaded.getOg_currency()).isEqualTo("EUR");
            assertThat(reloaded.getOg_cost()).isEqualByComparingTo("60.00");
            assertThat(reloaded.getCad_cost()).isEqualByComparingTo("88.50");
            assertThat(reloaded.getSplit()).isEqualTo(2);
            assertThat(reloaded.getPayerId()).isEqualTo(guestAccount.getId());
            assertThat(reloaded.getParticipantsId())
                    .containsExactlyInAnyOrder(ownerAccount.getId(), guestAccount.getId());
        }

        @Test
        void isolatesExpensesByRoomAndEnforcesRoomScopedDelete() {
            Expense roomExpense = expenseService.add(
                    owner,
                    room.getId(),
                    "Dinner",
                    new BigDecimal("90.00"),
                    "CAD",
                    new BigDecimal("90.00"),
                    ownerAccount.getId(),
                    everyone()
            );
            Expense otherExpense = expenseService.add(
                    stranger,
                    otherRoom.getId(),
                    "Ramen",
                    new BigDecimal("25.00"),
                    "CAD",
                    new BigDecimal("25.00"),
                    strangerAccount.getId(),
                    List.of(strangerAccount.getId())
            );

            entityManager.flush();
            entityManager.clear();

            assertThat(expenseService.listForRoom(room.getId(), owner))
                    .extracting(Expense::getId)
                    .containsExactly(roomExpense.getId());

            assertThatThrownBy(() -> expenseService.delete(room.getId(), otherExpense.getId(), owner))
                    .isInstanceOf(ResponseStatusException.class)
                    .extracting(ex -> ((ResponseStatusException) ex).getStatusCode())
                    .isEqualTo(HttpStatus.NOT_FOUND);

            expenseService.delete(room.getId(), roomExpense.getId(), owner);
            entityManager.flush();
            entityManager.clear();

            assertThat(expenseRepo.findByRoomId(room.getId())).isEmpty();
            assertThat(expenseRepo.findByRoomId(otherRoom.getId())).hasSize(1);
        }

        @Test
        void blocksStrangerFromListingAddingOrDeletingExpenses() {
            Expense saved = expenseService.add(
                    owner,
                    room.getId(),
                    "Hotel",
                    new BigDecimal("300.00"),
                    "CAD",
                    new BigDecimal("300.00"),
                    ownerAccount.getId(),
                    everyone()
            );

            assertThatThrownBy(() -> expenseService.listForRoom(room.getId(), stranger))
                    .isInstanceOf(ResponseStatusException.class)
                    .extracting(ex -> ((ResponseStatusException) ex).getStatusCode())
                    .isEqualTo(HttpStatus.FORBIDDEN);

            assertThatThrownBy(() -> expenseService.add(
                    stranger,
                    room.getId(),
                    "Sneaky",
                    new BigDecimal("10.00"),
                    "CAD",
                    new BigDecimal("10.00"),
                    ownerAccount.getId(),
                    everyone()
            ))
                    .isInstanceOf(ResponseStatusException.class)
                    .extracting(ex -> ((ResponseStatusException) ex).getStatusCode())
                    .isEqualTo(HttpStatus.FORBIDDEN);

            assertThatThrownBy(() -> expenseService.delete(room.getId(), saved.getId(), guest))
                    .isInstanceOf(ResponseStatusException.class)
                    .extracting(ex -> ((ResponseStatusException) ex).getStatusCode())
                    .isEqualTo(HttpStatus.FORBIDDEN);
        }
    }

    @Nested
    class EndToEndSettlementsWithConversion {

        @Test
        void convertsForeignCurrencyViaExpenseClientAndComputesSettlementsFromDatabase() {
            RestClient.Builder builder = RestClient.builder();
            MockRestServiceServer server = MockRestServiceServer.bindTo(builder).build();
            ExpenseClient client = new ExpenseClient(builder);

            server.expect(requestTo("https://api.frankfurter.dev/v2/rate/USD/cad"))
                    .andExpect(method(HttpMethod.GET))
                    .andRespond(withSuccess("""
                            {"rate": 1.35}
                            """, MediaType.APPLICATION_JSON));

            BigDecimal usdAmount = new BigDecimal("100.00");
            BigDecimal convertedCad = client.convertToCAD("USD", usdAmount);
            assertThat(convertedCad).isEqualByComparingTo("135.00");
            server.verify();

            // Owner pays CAD 135.00 split 3 ways -> 45.00 each (guest & third owe owner 45.00)
            expenseService.add(
                    owner,
                    room.getId(),
                    "Train Pass",
                    usdAmount,
                    "USD",
                    convertedCad,
                    ownerAccount.getId(),
                    everyone()
            );

            // Guest pays CAD 30.00 split between owner & guest -> owner owes guest 15.00
            // Net: guest owes owner 30.00, third owes owner 45.00
            expenseService.add(
                    guest,
                    room.getId(),
                    "Groceries",
                    new BigDecimal("30.00"),
                    "CAD",
                    new BigDecimal("30.00"),
                    guestAccount.getId(),
                    List.of(ownerAccount.getId(), guestAccount.getId())
            );

            entityManager.flush();
            entityManager.clear();

            List<Settlement> settlements = expenseService.settlementsFor(room.getId(), thirdAccount == null ? owner : asView(thirdAccount));

            assertThat(settlementTexts(settlements)).containsExactlyInAnyOrder(
                    guestAccount.getId() + "->" + ownerAccount.getId() + ":30.00",
                    thirdAccount.getId() + "->" + ownerAccount.getId() + ":45.00"
            );
        }

        @Test
        void expenseClientThrowsWhenApiReturnsEmptyBodyOrServerError() {
            RestClient.Builder builder = RestClient.builder();
            MockRestServiceServer server = MockRestServiceServer.bindTo(builder).build();
            ExpenseClient client = new ExpenseClient(builder);

            server.expect(requestTo("https://api.frankfurter.dev/v2/rate/EUR/cad"))
                    .andExpect(method(HttpMethod.GET))
                    .andRespond(withSuccess("{}", MediaType.APPLICATION_JSON));

            assertThatThrownBy(() -> client.convertToCAD("EUR", new BigDecimal("50.00")))
                    .isInstanceOf(IllegalStateException.class);

            server.reset();
            server.expect(requestTo("https://api.frankfurter.dev/v2/rate/GBP/cad"))
                    .andExpect(method(HttpMethod.GET))
                    .andRespond(withServerError());

            assertThatThrownBy(() -> client.convertToCAD("GBP", new BigDecimal("50.00")))
                    .isInstanceOf(RuntimeException.class);
        }
    }
}