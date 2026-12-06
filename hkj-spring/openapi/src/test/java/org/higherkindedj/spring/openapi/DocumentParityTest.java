// Copyright (c) 2025 - 2026 Magnus Smith
// Licensed under the MIT License. See LICENSE.md in the project root for license information.
package org.higherkindedj.spring.openapi;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;

import java.util.List;
import org.higherkindedj.spring.openapi.app.ShopApplication;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.test.web.servlet.MockMvc;
import tools.jackson.databind.json.JsonMapper;

/**
 * The document is only worth reading if it says what the handlers do. Each request below is
 * answered by the real handler, and the status it writes must be one the document gives for the
 * operation: the status itself, or {@code default} for an error that chooses its own.
 */
@SpringBootTest(classes = ShopApplication.class)
@AutoConfigureMockMvc
@DisplayName("The document agrees with the handlers")
class DocumentParityTest {

  @Autowired private MockMvc mockMvc;
  @Autowired private JsonMapper jsonMapper;

  @ParameterizedTest(name = "{0} {1} -> {2}")
  @CsvSource({
    "/shop/items/{kind}, found, 200, OK",
    "/shop/items/{kind}, missing, 404, ItemNotFound",
    "/shop/items/{kind}, out-of-stock, 409, OutOfStock",
    "/shop/items/{kind}, reserved, 409, AlreadyReserved",
    "/shop/items/{kind}, discontinued, 410, Discontinued",
    "/shop/items/{kind}, declined, 402, PaymentDeclined",
    "/shop/items/{kind}, locked, 423, Locked",
    "/shop/items/{kind}, unexplained, 500, Unexplained",
    "/shop/items/{kind}, throttled, default, Throttled",
    "/shop/items/{kind}, throttled-long, default, Throttled",
    "/shop/items/{kind}, rejected, default, Rejected",
    "/shop/batches/{kind}, discontinued, 410, Discontinued",
    "/shop/batches/{kind}, mixed, 500, ShopError",
    "/shop/open/{kind}, base, default, OpenFailure",
    "/shop/open/{kind}, conflict, default, OpenFailure"
  })
  @DisplayName("The handler writes a status the document gives, under a response naming the error")
  void documentedStatus(String path, String kind, String documentedAs, String named)
      throws Exception {
    ShopDocument doc = ShopDocument.fetch(mockMvc, jsonMapper);
    int written = mockMvc.perform(get(path, kind)).andReturn().getResponse().getStatus();
    List<String> codes = doc.codes("get", path);

    if (documentedAs.equals("default")) {
      // The status is the value's, so only the default response can promise it
      assertThat(codes).contains("default");
    } else {
      assertThat(written).isEqualTo(Integer.parseInt(documentedAs));
      assertThat(codes).contains(documentedAs);
    }
    assertThat(doc.response("get", path, documentedAs).path("description").asString())
        .contains(named);
  }
}
