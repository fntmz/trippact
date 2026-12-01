package com.trippact.trippact;

import java.math.BigDecimal;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import org.junit.jupiter.api.Test;
import org.springframework.http.HttpMethod;
import org.springframework.http.MediaType;
import org.springframework.test.web.client.MockRestServiceServer;
import static org.springframework.test.web.client.match.MockRestRequestMatchers.method;
import static org.springframework.test.web.client.match.MockRestRequestMatchers.requestTo;
import static org.springframework.test.web.client.response.MockRestResponseCreators.withServerError;
import static org.springframework.test.web.client.response.MockRestResponseCreators.withSuccess;
import org.springframework.web.client.RestClient;

import com.trippact.trippact.expense.ExpenseClient;

class ExpenseClientTests {

    private static ExpenseClient newClient(MockRestServiceServer[] serverHolder) {
        RestClient.Builder builder = RestClient.builder();
        serverHolder[0] = MockRestServiceServer.bindTo(builder).build();
        return new ExpenseClient(builder);
    }

    @Test
    void getsRateAndConvertsToCad() {
        MockRestServiceServer[] server = new MockRestServiceServer[1];
        ExpenseClient client = newClient(server);

        server[0].expect(requestTo("https://api.frankfurter.dev/v2/rate/USD/cad"))
                .andExpect(method(HttpMethod.GET))
                .andRespond(withSuccess("""
                        {"rate": 1.3567}
                        """, MediaType.APPLICATION_JSON));

        BigDecimal converted = client.convertToCAD("USD", new BigDecimal("10.00"));
        assertThat(converted).isEqualByComparingTo("13.57");
        server[0].verify();
    }

    @Test
    void throwsOnEmptyRateOrServerError() {
        MockRestServiceServer[] server = new MockRestServiceServer[1];
        ExpenseClient client = newClient(server);

        server[0].expect(requestTo("https://api.frankfurter.dev/v2/rate/EUR/cad"))
                .andExpect(method(HttpMethod.GET))
                .andRespond(withSuccess("{}", MediaType.APPLICATION_JSON));

        assertThatThrownBy(() -> client.getRate("EUR", "cad"))
                .isInstanceOf(IllegalStateException.class);

        server[0].reset();
        server[0].expect(requestTo("https://api.frankfurter.dev/v2/rate/GBP/cad"))
                .andExpect(method(HttpMethod.GET))
                .andRespond(withServerError());

        assertThatThrownBy(() -> client.getRate("GBP", "cad"))
                .isInstanceOf(RuntimeException.class);
    }
}