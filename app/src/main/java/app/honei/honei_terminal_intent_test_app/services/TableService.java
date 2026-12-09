package app.honei.honei_terminal_intent_test_app.services;

import android.content.SharedPreferences;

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
    private static final String KEY_TABLES = "tables";

    private final double[] tableAmounts = new double[TABLE_COUNT];
    private final boolean[] tablePaid = new boolean[TABLE_COUNT];
    private final List<TicketItem>[] tableItems = new ArrayList[TABLE_COUNT];
    private final int[] tableGuests = new int[TABLE_COUNT];
    /** Splits honei Terminal handed back, sent again on every Split. */
    private final JSONArray[] tableSplits = new JSONArray[TABLE_COUNT];

    /** Tables, bills and splits are kept in [prefs], like a real POS keeps its tabs. */
    private final SharedPreferences prefs;

    public TableService(SharedPreferences prefs) {
        this.prefs = prefs;
        if (!load()) generateRandomTables();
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
            tableGuests[i] = rnd.nextInt(5) + 2;
            tableSplits[i] = new JSONArray();
            tablePaid[i] = false;
            tableAmounts[i] = MathUtils.round2(total);
        }
        save();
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
        save();
    }

    public List<TicketItem> getTableItems(int index) {
        return tableItems[index];
    }

    /** The whole bill and its earlier splits, as the `tab` extra of INIT_TAB_PAYMENT. */
    public String buildTabPayload(int index) throws JSONException {
        JSONArray items = new JSONArray();
        for (TicketItem ti : tableItems[index]) {
            JSONArray modifiers = new JSONArray();
            for (ModifierDef md : ti.getModifiers()) {
                modifiers.put(new JSONObject().put("name", md.getName()));
            }
            items.put(new JSONObject()
                    .put("tabItemId", ti.getId())
                    .put("name", ti.getName())
                    .put("quantity", ti.getUnits())
                    .put("price", ti.getPrice())
                    .put("modifierOptions", modifiers));
        }
        return new JSONObject()
                .put("id", "table-" + (index + 1))
                .put("tableName", "Table " + (index + 1))
                .put("numberOfGuests", tableGuests[index])
                .put("totalDue", tableAmounts[index])
                .put("allowCashPayment", true)
                .put("items", items)
                .put("splits", tableSplits[index])
                .toString();
    }

    /** Keeps the new splits to send them back next time, and what is still due. */
    public void applyTabResult(int index, double totalDue, JSONArray splits) {
        for (int i = 0; i < splits.length(); i++) {
            tableSplits[index].put(splits.opt(i));
        }
        tableAmounts[index] = MathUtils.round2(totalDue);
        tablePaid[index] = totalDue <= 0;
        save();
    }

    private void save() {
        try {
            JSONArray tables = new JSONArray();
            for (int i = 0; i < TABLE_COUNT; i++) {
                JSONArray items = new JSONArray();
                for (TicketItem ti : tableItems[i]) {
                    JSONArray modifiers = new JSONArray();
                    for (ModifierDef md : ti.getModifiers()) {
                        modifiers.put(new JSONObject()
                                .put("name", md.getName())
                                .put("supplement", md.getSupplement()));
                    }
                    items.put(new JSONObject()
                            .put("id", ti.getId())
                            .put("units", ti.getUnits())
                            .put("name", ti.getName())
                            .put("unitPrice", ti.getUnitPrice())
                            .put("price", ti.getPrice())
                            .put("modifiers", modifiers));
                }
                tables.put(new JSONObject()
                        .put("amount", tableAmounts[i])
                        .put("paid", tablePaid[i])
                        .put("guests", tableGuests[i])
                        .put("splits", tableSplits[i])
                        .put("items", items));
            }
            prefs.edit().putString(KEY_TABLES, tables.toString()).apply();
        } catch (JSONException e) {
            throw new IllegalStateException(e);
        }
    }

    /** False when nothing valid is stored. */
    private boolean load() {
        try {
            JSONArray tables = new JSONArray(prefs.getString(KEY_TABLES, "[]"));
            if (tables.length() != TABLE_COUNT) return false;
            for (int i = 0; i < TABLE_COUNT; i++) {
                JSONObject table = tables.getJSONObject(i);
                JSONArray items = table.getJSONArray("items");
                List<TicketItem> list = new ArrayList<>();
                for (int k = 0; k < items.length(); k++) {
                    JSONObject item = items.getJSONObject(k);
                    TicketItem ti = new TicketItem();
                    ti.setId(item.getString("id"));
                    ti.setUnits(item.getInt("units"));
                    ti.setName(item.getString("name"));
                    ti.setUnitPrice(item.getDouble("unitPrice"));
                    ti.setPrice(item.getDouble("price"));
                    JSONArray modifiers = item.getJSONArray("modifiers");
                    for (int m = 0; m < modifiers.length(); m++) {
                        JSONObject md = modifiers.getJSONObject(m);
                        ti.getModifiers().add(new ModifierDef(md.getString("name"), md.getDouble("supplement")));
                    }
                    list.add(ti);
                }
                tableItems[i] = list;
                tableAmounts[i] = table.getDouble("amount");
                tablePaid[i] = table.getBoolean("paid");
                tableGuests[i] = table.getInt("guests");
                tableSplits[i] = table.getJSONArray("splits");
            }
            return true;
        } catch (JSONException e) {
            return false;
        }
    }
}
