package com.ankit.joblens.contracting;

import java.math.BigDecimal;
import java.util.List;

public record UpdateContractProposalRequest(String title, String summary, List<Item> items) {
  public record Item(long id, String title, String description, BigDecimal amount) {}
}
