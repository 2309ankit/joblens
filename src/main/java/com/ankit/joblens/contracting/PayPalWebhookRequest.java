package com.ankit.joblens.contracting;

import tools.jackson.databind.JsonNode;

public record PayPalWebhookRequest(
    String transmissionId,
    String transmissionTime,
    String certificateUrl,
    String authenticationAlgorithm,
    String transmissionSignature,
    JsonNode event) {}
