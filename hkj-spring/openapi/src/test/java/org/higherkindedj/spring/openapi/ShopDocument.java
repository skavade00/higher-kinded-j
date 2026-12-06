// Copyright (c) 2025 - 2026 Magnus Smith
// Licensed under the MIT License. See LICENSE.md in the project root for license information.
package org.higherkindedj.spring.openapi;

import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;

import java.util.ArrayList;
import java.util.List;
import org.springframework.test.web.servlet.MockMvc;
import tools.jackson.databind.JsonNode;
import tools.jackson.databind.json.JsonMapper;

/** Reads the shop's OpenAPI document, and the parts of it the tests look at. */
record ShopDocument(JsonNode root) {

  static ShopDocument fetch(MockMvc mockMvc, JsonMapper jsonMapper) throws Exception {
    String body =
        mockMvc.perform(get("/v3/api-docs")).andReturn().getResponse().getContentAsString();
    return new ShopDocument(jsonMapper.readTree(body));
  }

  JsonNode responses(String method, String path) {
    return root.path("paths").path(path).path(method).path("responses");
  }

  JsonNode response(String method, String path, String code) {
    return responses(method, path).path(code);
  }

  JsonNode schema(String method, String path, String code, String mediaType) {
    return response(method, path, code).path("content").path(mediaType).path("schema");
  }

  JsonNode json(String method, String path, String code) {
    return schema(method, path, code, "application/json");
  }

  List<String> codes(String method, String path) {
    return new ArrayList<>(responses(method, path).propertyNames());
  }

  JsonNode component(String name) {
    return root.path("components").path("schemas").path(name);
  }

  List<String> components() {
    return new ArrayList<>(root.path("components").path("schemas").propertyNames());
  }
}
