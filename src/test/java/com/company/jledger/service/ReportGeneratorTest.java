package com.company.jledger.service;

import static org.junit.jupiter.api.Assertions.assertEquals;

import com.company.jledger.model.Account;
import com.company.jledger.model.Amount;
import com.company.jledger.model.Currency;
import com.company.jledger.model.Label;
import com.company.jledger.model.Transaction;
import java.io.ByteArrayOutputStream;
import java.io.PrintStream;
import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.Arrays;
import java.util.Collections;
import java.util.List;
import java.util.stream.Collectors;
import org.junit.jupiter.api.Test;

class ReportGeneratorTest {

  @Test
  void keepsBalancesSeparatePerCurrency() {
    ReportGenerator generator = new ReportGenerator(Arrays.asList(
        transaction("Income:Salary", "-1000", "USD", "Assets:Bank"),
        transaction("Assets:Bank", "-1000", "NOK", "Expenses:Food"),
        transaction("Assets:Bank", "-200", "NOK", "Expenses:Food")));

    assertEquals(Arrays.asList("NOK -1200", "USD 1000"), balances(generator, "Assets:Bank"));
    assertEquals(Collections.singletonList("NOK 1200"), balances(generator, "Expenses"));
  }

  @Test
  void listsEachSideOnceForTransferWithinSameParent() {
    ReportGenerator generator = new ReportGenerator(Collections.singletonList(
        transaction("Assets:Bank", "-100", "NOK", "Assets:Cash")));

    PrintStream original = System.out;
    ByteArrayOutputStream output = new ByteArrayOutputStream();
    System.setOut(new PrintStream(output, true));
    try {
      generator.listAccountTransactions(new Label("Assets"));
    } finally {
      System.setOut(original);
    }

    List<String> rows = Arrays.stream(output.toString().split("\\R"))
        .filter(line -> line.contains("2020-02-01"))
        .map(line -> line.replaceAll("\\s+", ""))
        .sorted()
        .collect(Collectors.toList());
    assertEquals(Arrays.asList(
        "|2020-02-01|Transfer|Assets:Bank|NOK100|",
        "|2020-02-01|Transfer|Assets:Cash|NOK-100|"), rows);
    assertEquals(Collections.singletonList("NOK 0"), balances(generator, "Assets"));
  }

  private List<String> balances(ReportGenerator generator, String label) {
    return generator.calculateBalances().stream()
        .filter(balance -> balance.getLabelNamespace().equals(label))
        .map(balance -> balance.getAmount().toString())
        .sorted()
        .collect(Collectors.toList());
  }

  private Transaction transaction(String from, String amount, String currency, String to) {
    Amount fromAmount = Amount.builder()
        .bigDecimal(new BigDecimal(amount))
        .currency(new Currency(currency))
        .build();
    return Transaction.builder()
        .date(LocalDate.of(2020, 2, 1))
        .description("Transfer")
        .fromAccount(new Account(from))
        .toAccount(new Account(to))
        .fromAmount(fromAmount)
        .toAmount(fromAmount.reverse())
        .build();
  }
}
