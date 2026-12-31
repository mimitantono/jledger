package com.company.jledger.service;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

import com.company.jledger.model.Currency;
import com.company.jledger.model.FailConversion;
import com.company.jledger.model.Transaction;
import java.math.BigDecimal;
import java.time.LocalDate;
import java.time.format.DateTimeFormatter;
import java.time.format.ResolverStyle;
import java.util.Collections;
import java.util.List;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;
import org.junit.jupiter.params.provider.ValueSource;

class TransactionImporterTest {

  private final Currency defaultCurrency = new Currency("USD");
  private final DateTimeFormatter importFormat = DateTimeFormatter.ofPattern("d.M.uuuu")
      .withResolverStyle(ResolverStyle.STRICT);

  @Test
  void parsesTransactionWithoutExplicitToAmount() {
    TransactionImporter importer = new TransactionImporter(defaultCurrency, importFormat);

    List<FailConversion> failures = importer.readTransactions(Collections.singletonList(
        "01.02.2020,Salary,Income:Salary,1000,Assets:Bank"));

    assertTrue(failures.isEmpty(), () -> "Unexpected failures: " + failures);
    assertEquals(1, importer.getTransactions().size());
    Transaction transaction = importer.getTransactions().get(0);
    assertEquals(LocalDate.of(2020, 2, 1), transaction.getDate());
    assertEquals(new BigDecimal("-1000"), transaction.getToAmount().getBigDecimal());
    assertEquals(defaultCurrency, transaction.getToAmount().getCurrency());
  }

  @Test
  void parsesTransactionWithExplicitBalancedToAmount() {
    TransactionImporter importer = new TransactionImporter(defaultCurrency, importFormat);

    List<FailConversion> failures = importer.readTransactions(Collections.singletonList(
        "05.03.2021,Coffee,Assets:Bank,-5.25,Expenses:Food,5.25"));

    assertTrue(failures.isEmpty(), () -> "Unexpected failures: " + failures);
    assertEquals(1, importer.getTransactions().size());
    Transaction transaction = importer.getTransactions().get(0);
    assertEquals(new BigDecimal("5.25"), transaction.getToAmount().getBigDecimal());
    assertEquals(new BigDecimal("-5.25"), transaction.getFromAmount().getBigDecimal());
  }

  @Test
  void recordsFailureWhenExplicitToAmountIsNotBalanced() {
    TransactionImporter importer = new TransactionImporter(defaultCurrency, importFormat);

    List<FailConversion> failures = importer.readTransactions(Collections.singletonList(
        "10.04.2021,Adjustment,Assets:Bank,100,Expenses:Fees,-99.50"));

    assertEquals(1, failures.size());
    assertTrue(importer.getTransactions().isEmpty());
  }

  @ParameterizedTest
  @CsvSource({
      "-1 000,-1000,USD",
      "1 234 567.89 NOK,1234567.89,NOK",
      "1\u00A0000,1000,USD",
      "-5.25 EUR,-5.25,EUR",
      "1000,1000,USD"})
  void parsesAmounts(String input, BigDecimal expected, String currency) {
    TransactionImporter importer = new TransactionImporter(defaultCurrency, importFormat);

    List<FailConversion> failures = importer.readTransactions(Collections.singletonList(
        "01.02.2020,Pay,Income:Salary," + input + ",Assets:Bank"));

    assertTrue(failures.isEmpty(), () -> "Unexpected failures: " + failures);
    Transaction transaction = importer.getTransactions().get(0);
    assertEquals(expected, transaction.getFromAmount().getBigDecimal());
    assertEquals(new Currency(currency), transaction.getFromAmount().getCurrency());
  }

  @ParameterizedTest
  @ValueSource(strings = {"1 00", "100 200 3", "abc", "", "1 NOK extra"})
  void rejectsMalformedAmounts(String input) {
    assertRejected("01.02.2020,Pay,Income:Salary," + input + ",Assets:Bank");
  }

  @ParameterizedTest
  @ValueSource(strings = {"45.13.2020", "30.02.2020", "01.02.20", "2020-02-01"})
  void rejectsInvalidDates(String date) {
    assertRejected(date + ",Pay,Income:Salary,-10,Assets:Bank");
  }

  @Test
  void acceptsDatesWithoutLeadingZeros() {
    TransactionImporter importer = new TransactionImporter(defaultCurrency, importFormat);

    importer.readTransactions(Collections.singletonList("1.2.2020,Pay,Income:Salary,-10,Assets:Bank"));

    assertEquals(LocalDate.of(2020, 2, 1), importer.getTransactions().get(0).getDate());
  }

  @ParameterizedTest
  @CsvSource({
      "-1000 NOK,100 USD,1 USD = 10 NOK",
      "-100 USD,1000 NOK,1 USD = 10 NOK",
      "-1000 NOK,95.5 USD,1 USD = 10.4712 NOK",
      "100 USD,-100 NOK,1 NOK = 1 USD"})
  void acceptsExchangeAndDescribesImpliedRate(String from, String to, String expectedRate) {
    TransactionImporter importer = new TransactionImporter(defaultCurrency, importFormat);

    List<FailConversion> failures = importer.readTransactions(Collections.singletonList(
        "01.02.2020,FX,Assets:A," + from + ",Assets:B," + to));

    assertTrue(failures.isEmpty(), () -> "Unexpected failures: " + failures);
    assertEquals(expectedRate, importer.getTransactions().get(0).describeImpliedRate());
  }

  @ParameterizedTest
  @ValueSource(strings = {
      "-1000 NOK,Assets:B,-100 USD",
      "-1000 NOK,Assets:B,0 USD",
      "0 NOK,Assets:B,100 USD",
      "-1000 NOK,Assets:B,100 NOK"})
  void rejectsInvalidAmountPairs(String amounts) {
    assertRejected("01.02.2020,FX,Assets:A," + amounts);
  }

  @Test
  void toAmountWithoutCurrencyInheritsFromCurrency() {
    TransactionImporter importer = new TransactionImporter(defaultCurrency, importFormat);

    importer.readTransactions(Collections.singletonList(
        "01.02.2020,Food,Assets:Bank,-100 EUR,Expenses:Food,100"));

    Transaction transaction = importer.getTransactions().get(0);
    assertEquals(new Currency("EUR"), transaction.getToAmount().getCurrency());
  }

  private void assertRejected(String line) {
    TransactionImporter importer = new TransactionImporter(defaultCurrency, importFormat);

    assertEquals(1, importer.readTransactions(Collections.singletonList(line)).size());
    assertTrue(importer.getTransactions().isEmpty());
  }
}
