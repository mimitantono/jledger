package com.company.jledger.service;

import com.company.jledger.model.AccountBalance;
import com.company.jledger.model.Amount;
import com.company.jledger.model.Currency;
import com.company.jledger.model.Label;
import com.company.jledger.model.Transaction;
import java.math.BigDecimal;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.Map.Entry;
import java.util.Set;
import lombok.extern.log4j.Log4j;

@Log4j
public class ReportGenerator {

  private final List<Transaction> transactions;
  private final Map<Label, List<Transaction>> transactionMap;

  public ReportGenerator(List<Transaction> transactions) {
    this.transactions = transactions;
    this.transactionMap = organizeByLabels();
  }

  public void generateReport() {
    List<AccountBalance> accountBalances = calculateBalances();
    new ReportDecorator().printBalances(accountBalances);
  }

  public void listAccountTransactions(Label label) {
    System.out.println("Transactions for: " + label);
    if (!transactionMap.containsKey(label)) {
      System.out.println("N/A");
      return;
    }
    new ReportDecorator().printTransactions(transactionMap, label);
  }

  List<AccountBalance> calculateBalances() {
    List<AccountBalance> accountBalances = new ArrayList<>();
    for (Entry<Label, List<Transaction>> e : transactionMap.entrySet()) {
      Label label = e.getKey();
      Map<Currency, BigDecimal> balances = new LinkedHashMap<>();
      for (Transaction transaction : e.getValue()) {
        if (transaction.getFromAccount().hasLabel(label)) {
          addAmount(balances, transaction.getFromAmount());
        }
        if (transaction.getToAccount().hasLabel(label)) {
          addAmount(balances, transaction.getToAmount());
        }
      }
      balances.forEach((currency, balance) ->
          accountBalances.add(new AccountBalance(label, Amount.builder().currency(currency).bigDecimal(balance).build())));
    }
    return accountBalances;
  }

  private void addAmount(Map<Currency, BigDecimal> balances, Amount amount) {
    balances.merge(amount.getCurrency(), amount.getBigDecimal(), BigDecimal::add);
  }

  private Map<Label, List<Transaction>> organizeByLabels() {
    Map<Label, List<Transaction>> map = new HashMap<>();
    for (Transaction transaction : transactions) {
      Set<Label> labels = new LinkedHashSet<>(transaction.getFromAccount().getLabels());
      labels.addAll(transaction.getToAccount().getLabels());
      labels.forEach(label ->
          map.computeIfAbsent(label, x -> new ArrayList<>()).add(transaction));
    }
    return map;
  }
}
