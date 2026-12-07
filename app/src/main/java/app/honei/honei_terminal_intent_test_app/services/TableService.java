package app.honei.honei_terminal_intent_test_app.services;

import app.honei.honei_terminal_intent_test_app.data.MenuData;
import app.honei.honei_terminal_intent_test_app.models.MenuItemDef;
import app.honei.honei_terminal_intent_test_app.models.ModifierDef;
import app.honei.honei_terminal_intent_test_app.models.TicketItem;
import app.honei.honei_terminal_intent_test_app.utils.MathUtils;

import org.json.JSONArray;
import org.json.JSONException;
import org.json.JSONObject;

import java.util.ArrayList;
import java.util.List;
import java.util.Random;

public class TableService {
    private static final int TABLE_COUNT = 12;
    private static final int MIN_ITEMS_PER_TABLE = 1;
    private static final int MAX_ITEMS_PER_TABLE = 4;
    private static final int MIN_UNITS = 1;
    private static final int MAX_UNITS = 3;

    private final double[] tableAmounts = new double[TABLE_COUNT];
    private final boolean[] tablePaid = new boolean[TABLE_COUNT];
    private final List<TicketItem>[] tableItems = new ArrayList[TABLE_COUNT];

    public TableService() {
        generateRandomTables();
    }

    public void generateRandomTables() {
        Random rnd = new Random();
        for (int i = 0; i < TABLE_COUNT; i++) {
            List<TicketItem> items = new ArrayList<>();
            int itemCount = rnd.nextInt(MAX_ITEMS_PER_TABLE - MIN_ITEMS_PER_TABLE + 1) + MIN_ITEMS_PER_TABLE;

            for (int k = 0; k < itemCount; k++) {
                MenuItemDef chosen = MenuData.MENU[rnd.nextInt(MenuData.MENU.length)];
                TicketItem ti = new TicketItem();
                ti.setId("item-" + (k + 1));
                ti.setUnits(rnd.nextInt(MAX_UNITS - MIN_UNITS + 1) + MIN_UNITS);
                ti.setName(chosen.getName());
                ti.setUnitPrice(MathUtils.round2(chosen.getUnitPrice()));

                if (chosen.getPossibleModifiers() != null && chosen.getPossibleModifiers().length > 0) {
                    int modsToAdd = rnd.nextInt(3);
                    for (int m = 0; m < modsToAdd; m++) {
                        ModifierDef mod = chosen.getPossibleModifiers()[rnd.nextInt(chosen.getPossibleModifiers().length)];
                        boolean exists = false;
                        for (ModifierDef md : ti.getModifiers()) {
                            if (md.getName().equals(mod.getName())) {
                                exists = true;
                                break;
                            }
                        }
                        if (!exists) ti.getModifiers().add(mod);
                    }
                }

                double modsSum = 0.0;
                for (ModifierDef md : ti.getModifiers()) modsSum += md.getSupplement();

                ti.setPrice(MathUtils.round2(ti.getUnits() * (ti.getUnitPrice() + modsSum)));
                items.add(ti);
            }

            // Prices include tax, so the amount due is the sum of the items.
            double total = 0.0;
            for (TicketItem ti : items) total += ti.getPrice();

            tableItems[i] = items;
            tablePaid[i] = false;
            tableAmounts[i] = MathUtils.round2(total);
        }
    }

    public int getTableCount() {
        return TABLE_COUNT;
    }

    public double getTableAmount(int index) {
        return tableAmounts[index];
    }

    public boolean isTablePaid(int index) {
        return tablePaid[index];
    }

    public void setTablePaid(int index, boolean paid) {
        tablePaid[index] = paid;
    }

    public List<TicketItem> getTableItems(int index) {
        return tableItems[index];
    }

    /** The table's pending items, as the `tab` extra of INIT_TAB_PAYMENT. */
    public String buildTabPayload(int index) throws JSONException {
        JSONArray items = new JSONArray();
        for (TicketItem ti : tableItems[index]) {
            JSONArray modifiers = new JSONArray();
            for (ModifierDef md : ti.getModifiers()) {
                modifiers.put(new JSONObject().put("name", md.getName()).put("price", md.getSupplement()));
            }
            items.put(new JSONObject()
                    .put("id", ti.getId())
                    .put("name", ti.getName())
                    .put("quantity", ti.getUnits())
                    .put("unitPrice", ti.getUnitPrice())
                    .put("total", ti.getPrice())
                    .put("modifiers", modifiers)
                    .put("totalParts", ti.getTotalParts())
                    .put("paidPartIndices", new JSONArray(ti.getPaidParts())));
        }
        return new JSONObject()
                .put("reference", "table-" + (index + 1))
                .put("tableName", "Table " + (index + 1))
                .put("remainingAmount", tableAmounts[index])
                .put("items", items)
                .toString();
    }

    /** Drops the items paid in full, keeps the parts paid of divided ones and what is still due. */
    public void applyTabPayments(int index, double remainingAmount, JSONArray payments) {
        for (int p = 0; p < payments.length(); p++) {
            JSONObject payment = payments.optJSONObject(p);
            if (payment == null) continue;
            JSONArray paidIds = payment.optJSONArray("paidItemIds");
            for (int i = 0; paidIds != null && i < paidIds.length(); i++) {
                String id = paidIds.optString(i);
                tableItems[index].removeIf(ti -> ti.getId().equals(id));
            }
            JSONArray itemParts = payment.optJSONArray("itemParts");
            for (int i = 0; itemParts != null && i < itemParts.length(); i++) {
                applyItemParts(index, itemParts.optJSONObject(i));
            }
        }
        tableAmounts[index] = MathUtils.round2(remainingAmount);
        tablePaid[index] = remainingAmount <= 0;
    }

    private void applyItemParts(int index, JSONObject parts) {
        if (parts == null) return;
        String id = parts.optString("tabItemId");
        JSONArray indices = parts.optJSONArray("partIndices");
        for (TicketItem ti : tableItems[index]) {
            if (!ti.getId().equals(id)) continue;
            ti.setTotalParts(parts.optInt("totalParts", 1));
            for (int i = 0; indices != null && i < indices.length(); i++) {
                ti.getPaidParts().add(indices.optInt(i));
            }
        }
        tableItems[index].removeIf(ti -> ti.getPaidParts().size() >= ti.getTotalParts());
    }
}
