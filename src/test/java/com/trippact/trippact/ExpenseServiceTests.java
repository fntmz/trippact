package com.trippact.trippact;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.TreeSet;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Nested;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import static org.mockito.ArgumentMatchers.any;
import org.mockito.Mock;
import static org.mockito.Mockito.lenient;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.times;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;
import org.mockito.junit.jupiter.MockitoExtension;
import org.mockito.junit.jupiter.MockitoSettings;
import org.mockito.quality.Strictness;
import org.springframework.http.HttpStatus;
import org.springframework.web.server.ResponseStatusException;

import com.trippact.trippact.account.AccountRole;
import com.trippact.trippact.account.AccountService.UserView;
import com.trippact.trippact.account.AppUser;
import com.trippact.trippact.account.UserRepository;
import com.trippact.trippact.expense.Expense;
import com.trippact.trippact.expense.ExpenseRepository;
import com.trippact.trippact.expense.ExpenseService;
import com.trippact.trippact.expense.ExpenseService.Settlement;
import com.trippact.trippact.models.Room;
import com.trippact.trippact.models.RoomRepository;

// Lenient on purpose: the service may look people up with findById, findAllById or findByEmailIn,
// and all three are answered below, so the tests don't care which one it uses.
@ExtendWith(MockitoExtension.class)
@MockitoSettings(strictness = Strictness.LENIENT)
class ExpenseServiceTests {

    private static final Long OWNER_ID = 1L;
    private static final Long GUEST_ID = 2L;
    private static final Long THIRD_ID = 3L;
    private static final Long STRANGER_ID = 9L;
    private static final Long ROOM_ID = 42L;
    private static final Long EXPENSE_ID = 7L;

    private static final String OWNER_EMAIL = "owner@example.com";
    private static final String GUEST_EMAIL = "guest@example.com";
    private static final String THIRD_EMAIL = "third@example.com";
    private static final String STRANGER_EMAIL = "stranger@example.com";

    private static final List<Long> EVERYONE = List.of(OWNER_ID, GUEST_ID, THIRD_ID);

    @Mock
    private ExpenseRepository expenseRepo;
    @Mock
    private RoomRepository roomRepo;
    @Mock
    private UserRepository users;

    private ExpenseService service;

    private final UserView owner = user(OWNER_ID, OWNER_EMAIL);
    private final UserView guest = user(GUEST_ID, GUEST_EMAIL);
    private final UserView stranger = user(STRANGER_ID, STRANGER_EMAIL);

    // ---------- the two places that depend on ExpenseService's exact signatures ----------

    private ExpenseService newService() {
        return new ExpenseService(expenseRepo, roomRepo, users);
    }

    private Expense callAdd(UserView who, Long roomId, String description, BigDecimal ogCost, String currency,
                            BigDecimal cadCost, Long payerId, List<Long> participants) {
        return service.add(who, roomId, description, ogCost, currency, cadCost, payerId, participants);
    }

    // ---------- fixtures ----------

    @BeforeEach
    void setUp() {
        service = newService();

        AppUser ownerAccount = account(OWNER_ID, OWNER_EMAIL, "Owner");
        AppUser guestAccount = account(GUEST_ID, GUEST_EMAIL, "Guest");
        AppUser thirdAccount = account(THIRD_ID, THIRD_EMAIL, "Third");
        AppUser strangerAccount = account(STRANGER_ID, STRANGER_EMAIL, "Stranger");
        List<AppUser> everyAccount = List.of(ownerAccount, guestAccount, thirdAccount, strangerAccount);

        // Only the three room members are in the room; the stranger has an account but isn't in it.
        lenient().when(users.findByEmailIn(any())).thenReturn(List.of(ownerAccount, guestAccount, thirdAccount));
        lenient().when(users.findAllById(any())).thenAnswer(invocation -> {
            Iterable<Long> ids = invocation.getArgument(0);
            List<AppUser> found = new ArrayList<>();
            for (Long id : ids) {
                everyAccount.stream().filter(a -> a.getId().equals(id)).findFirst().ifPresent(found::add);
            }
            return found;
        });
        for (AppUser account : everyAccount) {
            lenient().when(users.findById(account.getId())).thenReturn(Optional.of(account));
        }

        lenient().when(expenseRepo.save(any(Expense.class))).thenAnswer(invocation -> invocation.getArgument(0));
    }

    private static UserView user(Long id, String email) {
        return new UserView(id, "Display " + id, email, AccountRole.USER);
    }

    private static AppUser account(long id, String email, String name) {
        AppUser account = mock(AppUser.class);
        lenient().when(account.getId()).thenReturn(id);
        lenient().when(account.getEmail()).thenReturn(email);
        lenient().when(account.getDisplayName()).thenReturn(name);
        return account;
    }

    private static Room room(long id, long ownerId, String code, String... members) {
        Room room = new Room(ownerId, "Trip", "Paris", code, new ArrayList<>(List.of(members)));
        room.setId(id);
        return room;
    }

    private Room existingRoom() {
        Room room = room(ROOM_ID, OWNER_ID, "abc123", OWNER_EMAIL, GUEST_EMAIL, THIRD_EMAIL);
        when(roomRepo.findById(ROOM_ID)).thenReturn(Optional.of(room));
        return room;
    }

    private void noRoom() {
        when(roomRepo.findById(ROOM_ID)).thenReturn(Optional.empty());
    }

    // Built with the constructor, which is also what saves participants.size() as the split.
    private static Expense expense(Long payerId, String cadCost, List<Long> participants) {
        BigDecimal cost = new BigDecimal(cadCost);
        return new Expense(ROOM_ID, "Dinner", "CAD", cost, cost, participants.size(),payerId, participants);
    }

    private void givenExpenses(Expense... expenses) {
        when(expenseRepo.findByRoomId(ROOM_ID)).thenReturn(List.of(expenses));
    }

    private Expense savedExpense() {
        ArgumentCaptor<Expense> captor = ArgumentCaptor.forClass(Expense.class);
        verify(expenseRepo).save(captor.capture());
        return captor.getValue();
    }

    private static void assertStatus(Throwable thrown, HttpStatus expected) {
        assertThat(thrown).isInstanceOf(ResponseStatusException.class);
        assertThat(((ResponseStatusException) thrown).getStatusCode()).isEqualTo(expected);
    }

    // "2->1:30.00" means user 2 pays user 1 CAD 30.00. Amounts are compared to the cent, whatever their scale.
    private static List<String> texts(List<Settlement> settlements) {
        return settlements.stream()
                .map(s -> s.fromUserId() + "->" + s.toUserId() + ":" + s.amountCad().setScale(2, RoundingMode.UNNECESSARY))
                .toList();
    }

    private void assertAddRejected(String description, BigDecimal ogCost, String currency,
                                   BigDecimal cadCost, Long payerId, List<Long> participants) {
        assertThatThrownBy(() -> callAdd(owner, ROOM_ID, description, ogCost, currency, cadCost, payerId, participants))
                .isInstanceOf(IllegalArgumentException.class);
        verify(expenseRepo, never()).save(any());
    }

    @Nested
    class AddExpense {

        @Test
        void memberAdds() {
            // saved with trimmed text, the conversion that was passed in, and split = number of people
            existingRoom();

            callAdd(guest, ROOM_ID, "  Dinner  ", new BigDecimal("100.00"), "USD",
                    new BigDecimal("137.12"), GUEST_ID, EVERYONE);

            Expense saved = savedExpense();
            assertThat(saved.getRoomId()).isEqualTo(ROOM_ID);
            assertThat(saved.getDescription()).isEqualTo("Dinner");
            assertThat(saved.getOg_currency()).isEqualTo("USD");
            assertThat(saved.getOg_cost()).isEqualByComparingTo("100.00");
            assertThat(saved.getCad_cost()).isEqualByComparingTo("137.12");
            assertThat(saved.getPayerId()).isEqualTo(GUEST_ID);
            assertThat(saved.getParticipantsId()).containsExactlyInAnyOrder(OWNER_ID, GUEST_ID, THIRD_ID);
            assertThat(saved.getSplit()).isEqualTo(3);
        }

        @Test
        void ownerAdds() {
            existingRoom();

            callAdd(owner, ROOM_ID, "Taxi", new BigDecimal("20.00"), "CAD",
                    new BigDecimal("20.00"), OWNER_ID, List.of(OWNER_ID, GUEST_ID));

            assertThat(savedExpense().getSplit()).isEqualTo(2);
        }

        @Test
        void duplicateParticipantsAreRemoved() {
            // the same person ticked twice is only charged once
            existingRoom();

            callAdd(owner, ROOM_ID, "Taxi", new BigDecimal("20.00"), "CAD",
                    new BigDecimal("20.00"), OWNER_ID, List.of(OWNER_ID, GUEST_ID, GUEST_ID, OWNER_ID));

            Expense saved = savedExpense();
            assertThat(saved.getParticipantsId()).containsExactlyInAnyOrder(OWNER_ID, GUEST_ID);
            assertThat(saved.getSplit()).isEqualTo(2);
        }

        @Test
        void payerCanSitOutTheSplit() {
            // someone can pay for the others without being part of the split
            existingRoom();

            callAdd(owner, ROOM_ID, "Gift", new BigDecimal("30.00"), "CAD",
                    new BigDecimal("30.00"), OWNER_ID, List.of(GUEST_ID, THIRD_ID));

            Expense saved = savedExpense();
            assertThat(saved.getPayerId()).isEqualTo(OWNER_ID);
            assertThat(saved.getParticipantsId()).containsExactlyInAnyOrder(GUEST_ID, THIRD_ID);
        }

        @Test
        void rejectsBlankOrMissingDescription() {
            existingRoom();

            assertAddRejected("   ", new BigDecimal("5.00"), "CAD", new BigDecimal("5.00"), OWNER_ID, EVERYONE);
            assertAddRejected(null, new BigDecimal("5.00"), "CAD", new BigDecimal("5.00"), OWNER_ID, EVERYONE);
        }

        @Test
        void rejectsDescriptionOver1000Characters() {
            existingRoom();

            assertAddRejected("x".repeat(1001), new BigDecimal("5.00"), "CAD", new BigDecimal("5.00"), OWNER_ID, EVERYONE);
        }

        @Test
        void rejectsZeroCost() {
            existingRoom();

            assertAddRejected("Dinner", BigDecimal.ZERO, "CAD", BigDecimal.ZERO, OWNER_ID, EVERYONE);
        }

        @Test
        void maximumCostIsAccepted() {
            // DECIMAL(10,2) tops out at 99,999,999.99
            existingRoom();

            callAdd(owner, ROOM_ID, "Villa", new BigDecimal("99999999.99"), "CAD",
                    new BigDecimal("99999999.99"), OWNER_ID, EVERYONE);

            assertThat(savedExpense().getCad_cost()).isEqualByComparingTo("99999999.99");
        }

        @Test
        void allSupportedCurrenciesAreAccepted() {
            existingRoom();

            for (String currency : List.of("CAD", "USD", "EUR", "GBP")) {
                callAdd(owner, ROOM_ID, "Lunch " + currency, new BigDecimal("10.00"), currency,
                        new BigDecimal("10.00"), OWNER_ID, EVERYONE);
            }

            verify(expenseRepo, times(4)).save(any(Expense.class));
        }

        @Test
        void rejectsNegativeCost() {
            existingRoom();

            assertAddRejected("Dinner", new BigDecimal("-1.00"), "CAD", new BigDecimal("-1.00"), OWNER_ID, EVERYONE);
        }

        @Test
        void rejectsTooManyDecimalPlaces() {
            existingRoom();

            assertAddRejected("Dinner", new BigDecimal("10.001"), "CAD", new BigDecimal("10.00"), OWNER_ID, EVERYONE);
            assertAddRejected("Dinner", new BigDecimal("10.00"), "CAD", new BigDecimal("10.001"), OWNER_ID, EVERYONE);
        }

        @Test
        void rejectsCostAboveLimit() {
            existingRoom();

            assertAddRejected("Dinner", new BigDecimal("100000000.00"), "CAD", new BigDecimal("10.00"), OWNER_ID, EVERYONE);
            assertAddRejected("Dinner", new BigDecimal("10.00"), "USD", new BigDecimal("100000000.00"), OWNER_ID, EVERYONE);
        }

        @Test
        void rejectsMissingCost() {
            // a missing amount, or a missing conversion, is rejected rather than crashing
            existingRoom();

            assertAddRejected("Dinner", null, "CAD", new BigDecimal("10.00"), OWNER_ID, EVERYONE);
            assertAddRejected("Dinner", new BigDecimal("10.00"), "CAD", null, OWNER_ID, EVERYONE);
        }

        @Test
        void rejectsBlankOrMissingCurrency() {
            existingRoom();

            assertAddRejected("Dinner", new BigDecimal("10.00"), null, new BigDecimal("10.00"), OWNER_ID, EVERYONE);
            assertAddRejected("Dinner", new BigDecimal("10.00"), "  ", new BigDecimal("10.00"), OWNER_ID, EVERYONE);
        }

        @Test
        void rejectsUnsupportedCurrency() {
            existingRoom();

            assertAddRejected("Dinner", new BigDecimal("10.00"), "JPY", new BigDecimal("10.00"), OWNER_ID, EVERYONE);
        }

        @Test
        void rejectsPayerOutsideTheRoom() {
            existingRoom();

            assertAddRejected("Dinner", new BigDecimal("10.00"), "CAD", new BigDecimal("10.00"), STRANGER_ID, EVERYONE);
        }

        @Test
        void rejectsParticipantOutsideTheRoom() {
            existingRoom();

            assertAddRejected("Dinner", new BigDecimal("10.00"), "CAD", new BigDecimal("10.00"),
                    OWNER_ID, List.of(OWNER_ID, STRANGER_ID));
        }

        @Test
        void rejectsEmptyParticipants() {
            existingRoom();

            assertAddRejected("Dinner", new BigDecimal("10.00"), "CAD", new BigDecimal("10.00"), OWNER_ID, List.of());
        }

        @Test
        void rejectsNullParticipants() {
            existingRoom();

            assertAddRejected("Dinner", new BigDecimal("10.00"), "CAD", new BigDecimal("10.00"), OWNER_ID, null);
        }

        @Test
        void strangerIsForbidden() {
            existingRoom();

            assertThatThrownBy(() -> callAdd(stranger, ROOM_ID, "Dinner", new BigDecimal("10.00"), "CAD",
                    new BigDecimal("10.00"), OWNER_ID, EVERYONE))
                    .satisfies(t -> assertStatus(t, HttpStatus.FORBIDDEN));

            verify(expenseRepo, never()).save(any());
        }

        @Test
        void notFound() {
            noRoom();

            assertThatThrownBy(() -> callAdd(owner, ROOM_ID, "Dinner", new BigDecimal("10.00"), "CAD",
                    new BigDecimal("10.00"), OWNER_ID, EVERYONE))
                    .satisfies(t -> assertStatus(t, HttpStatus.NOT_FOUND));

            verify(expenseRepo, never()).save(any());
        }
    }

    @Nested
    class ListExpenses {

        @Test
        void memberLists() {
            existingRoom();
            Expense dinner = expense(OWNER_ID, "90.00", EVERYONE);
            givenExpenses(dinner);

            assertThat(service.listForRoom(ROOM_ID, guest)).containsExactly(dinner);
        }

        @Test
        void strangerIsForbidden() {
            existingRoom();

            assertThatThrownBy(() -> service.listForRoom(ROOM_ID, stranger))
                    .satisfies(t -> assertStatus(t, HttpStatus.FORBIDDEN));
        }

        @Test
        void notFound() {
            noRoom();

            assertThatThrownBy(() -> service.listForRoom(ROOM_ID, owner))
                    .satisfies(t -> assertStatus(t, HttpStatus.NOT_FOUND));
        }
    }

    @Nested
    class DeleteExpense {

        @Test
        void ownerDeletes() {
            existingRoom();
            Expense expense = expense(GUEST_ID, "20.00", EVERYONE);
            when(expenseRepo.findByIdAndRoomId(EXPENSE_ID, ROOM_ID)).thenReturn(Optional.of(expense));

            service.delete(ROOM_ID, EXPENSE_ID, owner);

            verify(expenseRepo).delete(expense);
        }

        @Test
        void memberIsForbidden() {
            // only the organizer can delete
            existingRoom();

            assertThatThrownBy(() -> service.delete(ROOM_ID, EXPENSE_ID, guest))
                    .satisfies(t -> assertStatus(t, HttpStatus.FORBIDDEN));

            verify(expenseRepo, never()).delete(any());
        }

        @Test
        void strangerIsForbidden() {
            existingRoom();

            assertThatThrownBy(() -> service.delete(ROOM_ID, EXPENSE_ID, stranger))
                    .satisfies(t -> assertStatus(t, HttpStatus.FORBIDDEN));

            verify(expenseRepo, never()).delete(any());
        }

        @Test
        void expenseInAnotherRoom() {
            // the expense must belong to the room in the URL
            existingRoom();
            when(expenseRepo.findByIdAndRoomId(EXPENSE_ID, ROOM_ID)).thenReturn(Optional.empty());

            assertThatThrownBy(() -> service.delete(ROOM_ID, EXPENSE_ID, owner))
                    .satisfies(t -> assertStatus(t, HttpStatus.NOT_FOUND));

            verify(expenseRepo, never()).delete(any());
        }

        @Test
        void notFound() {
            noRoom();

            assertThatThrownBy(() -> service.delete(ROOM_ID, EXPENSE_ID, owner))
                    .satisfies(t -> assertStatus(t, HttpStatus.NOT_FOUND));

            verify(expenseRepo, never()).delete(any());
        }
    }

    @Nested
    class Settlements {

        @Test
        void noExpenses() {
            existingRoom();
            givenExpenses();

            assertThat(service.settlementsFor(ROOM_ID, owner)).isEmpty();
        }

        @Test
        void evenSplit() {
            // owner paid 90.00 for three people, so the other two owe the owner 30.00 each
            existingRoom();
            givenExpenses(expense(OWNER_ID, "90.00", EVERYONE));

            assertThat(texts(service.settlementsFor(ROOM_ID, owner)))
                    .containsExactlyInAnyOrder("2->1:30.00", "3->1:30.00");
        }

        @Test
        void oddCentsAreSharedOutExactly() {
            // 100.00 / 3 = 33.34 + 33.33 + 33.33. The owner's share is 33.34, so the owner is owed 66.66.
            existingRoom();
            givenExpenses(expense(OWNER_ID, "100.00", EVERYONE));

            List<Settlement> payments = service.settlementsFor(ROOM_ID, owner);

            assertThat(texts(payments)).containsExactlyInAnyOrder("2->1:33.33", "3->1:33.33");
            BigDecimal paidIn = payments.stream().map(Settlement::amountCad).reduce(BigDecimal.ZERO, BigDecimal::add);
            assertThat(paidIn).isEqualByComparingTo("66.66");
        }

        @Test
        void onlyTheSelectedPeopleShare() {
            // 90.01 paid by the guest, split between the owner and the guest only: the owner owes 45.01
            existingRoom();
            givenExpenses(expense(GUEST_ID, "90.01", List.of(OWNER_ID, GUEST_ID)));

            assertThat(texts(service.settlementsFor(ROOM_ID, owner))).containsExactly("1->2:45.01");
        }

        @Test
        void expensesCancelOut() {
            // the owner and the guest each paid 30.00 for the two of them
            existingRoom();
            givenExpenses(
                    expense(OWNER_ID, "30.00", List.of(OWNER_ID, GUEST_ID)),
                    expense(GUEST_ID, "30.00", List.of(OWNER_ID, GUEST_ID)));

            assertThat(service.settlementsFor(ROOM_ID, owner)).isEmpty();
        }

        @Test
        void payingForYourselfOwesNothing() {
            existingRoom();
            givenExpenses(expense(OWNER_ID, "50.00", List.of(OWNER_ID)));

            assertThat(service.settlementsFor(ROOM_ID, owner)).isEmpty();
        }

        @Test
        void expenseWithNoParticipantsIsIgnored() {
            existingRoom();
            givenExpenses(expense(OWNER_ID, "50.00", List.of()));

            assertThat(service.settlementsFor(ROOM_ID, owner)).isEmpty();
        }

        @Test
        void paymentsSettleEveryoneExactly() {
            // several expenses with awkward cents: after the suggested payments everyone is at exactly zero
            existingRoom();
            List<Expense> expenses = List.of(
                    expense(OWNER_ID, "100.00", EVERYONE),
                    expense(GUEST_ID, "50.00", EVERYONE),
                    expense(THIRD_ID, "10.01", List.of(OWNER_ID, GUEST_ID)));
            givenExpenses(expenses.toArray(new Expense[0]));

            List<Settlement> payments = service.settlementsFor(ROOM_ID, owner);

            // worked out separately, in whole cents: positive means owed, negative means owes
            Map<Long, Long> cents = new HashMap<>();
            for (Expense e : expenses) {
                long total = e.getCad_cost().movePointRight(2).longValueExact();
                List<Long> people = new ArrayList<>(new TreeSet<>(e.getParticipantsId()));
                long base = total / people.size();
                long extra = total % people.size();
                cents.merge(e.getPayerId(), total, Long::sum);
                for (int i = 0; i < people.size(); i++) {
                    cents.merge(people.get(i), -(base + (i < extra ? 1 : 0)), Long::sum);
                }
            }
            for (Settlement payment : payments) {
                long amount = payment.amountCad().movePointRight(2).longValueExact();
                cents.merge(payment.fromUserId(), amount, Long::sum);
                cents.merge(payment.toUserId(), -amount, Long::sum);
            }

            assertThat(cents.values()).allMatch(balance -> balance == 0L);
            assertThat(payments).hasSizeLessThanOrEqualTo(2);       // three people never need more than two payments
            assertThat(payments).allMatch(p -> p.amountCad().signum() > 0 && p.amountCad().scale() == 2);
        }

        @Test
        void strangerIsForbidden() {
            existingRoom();

            assertThatThrownBy(() -> service.settlementsFor(ROOM_ID, stranger))
                    .satisfies(t -> assertStatus(t, HttpStatus.FORBIDDEN));
        }

        @Test
        void notFound() {
            noRoom();

            assertThatThrownBy(() -> service.settlementsFor(ROOM_ID, owner))
                    .satisfies(t -> assertStatus(t, HttpStatus.NOT_FOUND));
        }
    }
}
