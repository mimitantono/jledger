package com.company.jledger.model;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.time.format.DateTimeFormatter;
import java.util.ArrayList;
import java.util.List;
import java.util.Objects;
import lombok.Builder;
import lombok.Getter;
import lombok.extern.log4j.Log4j;

@Log4j
@Builder
@Getter
public class Transaction {

  private final LocalDate date;
  private final String description;
  private final Account fromAccount;
  private final Account toAccount;
  private final Amount fromAmount;
  private Amount toAmount;

  public static String[] getColumnNames() {
    return new String[]{
        "Date",
        "Description",
        "Account",
        "Amount"
    };
  }

  public boolean isValid() {
    if (Objects.equals(fromAccount, toAccount)) {
      log.error("From and to account cannot be the same");
      return false;
    }
    if (fromAmount.getBigDecimal().add(toAmount.getBigDecimal()).compareTo(BigDecimal.ZERO) != 0) {
      log.error("From and to amount must be balanced");
      return false;
    }
    return true;
  }

  /**
   * Returns one row per side of the transaction that belongs to the label, so a transfer between two
   * accounts under the same label yields both sides.
   */
  public List<Object[]> getRows(Label label) {
    List<Object[]> rows = new ArrayList<>();
    if (fromAccount.hasLabel(label)) {
      rows.add(createRow(toAccount, fromAmount));
    }
    if (toAccount.hasLabel(label)) {
      rows.add(createRow(fromAccount, toAmount));
    }
    if (rows.isEmpty()) {
      throw new IllegalArgumentException("This should never happen");
    }
    return rows;
  }

  private Object[] createRow(Account counterAccount, Amount amount) {
    return new Object[]{
        date.format(DateTimeFormatter.ISO_DATE),
        description,
        counterAccount,
        amount};
  }
}
