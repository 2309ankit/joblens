package com.ankit.joblens.contracting;

import java.math.BigDecimal;

public record CreateContractProposalRequest(BigDecimal totalAmount, String currencyCode) {}
