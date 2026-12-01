package com.trippact.trippact;

import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.when;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.flash;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.redirectedUrl;

import java.math.BigDecimal;
import java.util.List;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Nested;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.setup.MockMvcBuilders;
import org.springframework.web.servlet.view.InternalResourceViewResolver;

import com.trippact.trippact.account.AccountRole;
import com.trippact.trippact.account.AccountService.UserView;
import com.trippact.trippact.account.UserRepository;
import com.trippact.trippact.controllers.AdminController;
import com.trippact.trippact.expense.Expense;
import com.trippact.trippact.expense.ExpenseRepository;
import com.trippact.trippact.models.RoomRepository;

@ExtendWith(MockitoExtension.class)
class AdminControllerTests {

    private static final long ROOM_ID = 42L;

    @Mock
    private UserRepository userRepository;
    @Mock
    private RoomRepository roomRepository;
    @Mock
    private ExpenseRepository expenseRepository;

    private MockMvc mvc;

    private final UserView admin = new UserView(9L, "Admin", "admin@example.com", AccountRole.ADMIN);
    private final UserView regularUser = new UserView(2L, "Guest", "guest@example.com", AccountRole.USER);

    @BeforeEach
    void setUp() {
        mvc = MockMvcBuilders
                .standaloneSetup(new AdminController(userRepository, roomRepository, expenseRepository))
                .setViewResolvers(new InternalResourceViewResolver("/WEB-INF/views/", ".jsp"))
                .build();
    }

    @Nested
    class DeleteRoom {

        @Test
        void adminDeletesRoomAndExpenses() throws Exception {
            // deleting a room from the admin page should also delete its expenses
            List<Expense> expenses = List.of(new Expense(ROOM_ID, "Dinner", "CAD",
                    new BigDecimal("40.00"), new BigDecimal("40.00"), 2, 1L, List.of(1L, 2L)));
            when(roomRepository.existsById(ROOM_ID)).thenReturn(true);
            when(expenseRepository.findByRoomId(ROOM_ID)).thenReturn(expenses);

            mvc.perform(post("/admin/rooms/{id}/delete", ROOM_ID).sessionAttr("user", admin))
                    .andExpect(redirectedUrl("/admin"))
                    .andExpect(flash().attribute("success", "Room deleted successfully."));

            verify(expenseRepository).deleteAll(expenses);
            verify(roomRepository).deleteById(ROOM_ID);
        }

        @Test
        void missingRoom() throws Exception {
            when(roomRepository.existsById(ROOM_ID)).thenReturn(false);

            mvc.perform(post("/admin/rooms/{id}/delete", ROOM_ID).sessionAttr("user", admin))
                    .andExpect(redirectedUrl("/admin"))
                    .andExpect(flash().attribute("error", "Room not found."));

            verify(roomRepository, never()).deleteById(any());
            verifyNoInteractions(expenseRepository);
        }

        @Test
        void regularUserCannotDelete() throws Exception {
            mvc.perform(post("/admin/rooms/{id}/delete", ROOM_ID).sessionAttr("user", regularUser))
                    .andExpect(redirectedUrl("/dashboard"));

            verifyNoInteractions(roomRepository, expenseRepository);
        }

        @Test
        void signedOutUserSentToLogin() throws Exception {
            mvc.perform(post("/admin/rooms/{id}/delete", ROOM_ID))
                    .andExpect(redirectedUrl("/login"));

            verifyNoInteractions(roomRepository, expenseRepository);
        }
    }
}
