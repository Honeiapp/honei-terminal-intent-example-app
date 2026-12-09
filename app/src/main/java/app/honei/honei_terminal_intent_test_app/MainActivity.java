package app.honei.honei_terminal_intent_test_app;

import android.app.Activity;
import android.app.AlertDialog;
import android.content.Intent;
import android.os.Bundle;
import android.util.Log;
import android.view.ViewGroup;
import android.widget.Button;
import android.widget.GridLayout;
import android.widget.LinearLayout;
import android.widget.ScrollView;
import android.widget.TextView;

import org.json.JSONArray;
import org.json.JSONException;

import app.honei.honei_terminal_intent_test_app.services.TableService;
import app.honei.honei_terminal_intent_test_app.ui.TableCard;
import app.honei.honei_terminal_intent_test_app.utils.TicketBuilder;

import java.text.NumberFormat;
import java.util.Locale;

public class MainActivity extends Activity
        implements TableCard.OnChargeClickListener, TableCard.OnSplitClickListener, TableCard.OnPrintClickListener {

    private static final String TAG = "TestCallerPOS";
    private static final int REQ_PAYMENT = 1001;
    private static final int REQ_TAB_PAYMENT = 1002;
    private static final int REQ_PRINT = 2001;
    private static final int GRID_COLUMNS = 3;
    private static final String KEY_PENDING_TABLE = "pendingTable";

    private TableService tableService;
    private GridLayout grid;
    private NumberFormat currencyFormatter;
    private int pendingTableIndex = -1;
    private TableCard[] tableCards;

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);

        tableService = new TableService(getSharedPreferences("test_pos", MODE_PRIVATE));
        // Android may recreate this activity while honei Terminal is open.
        if (savedInstanceState != null) {
            pendingTableIndex = savedInstanceState.getInt(KEY_PENDING_TABLE, -1);
        }
        currencyFormatter = NumberFormat.getCurrencyInstance(new Locale("es", "ES"));
        tableCards = new TableCard[tableService.getTableCount()];

        setupUI();
    }

    @Override
    protected void onSaveInstanceState(Bundle outState) {
        super.onSaveInstanceState(outState);
        outState.putInt(KEY_PENDING_TABLE, pendingTableIndex);
    }

    private void setupUI() {
        LinearLayout root = new LinearLayout(this);
        root.setOrientation(LinearLayout.VERTICAL);
        root.setPadding(36, 36, 36, 36);
        root.setLayoutParams(new ViewGroup.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.MATCH_PARENT));

        TextView title = new TextView(this);
        title.setText("Test POS");
        title.setTextSize(20f);
        root.addView(title);

        Button newTables = new Button(this);
        newTables.setText("New tables");
        newTables.setOnClickListener(v -> new AlertDialog.Builder(this)
                .setTitle("New tables")
                .setMessage("Discard every table and its splits?")
                .setPositiveButton("Discard", (d, which) -> {
                    tableService.generateRandomTables();
                    buildGrid();
                })
                .setNegativeButton("Cancel", null)
                .show());
        root.addView(newTables);

        ScrollView scroll = new ScrollView(this);
        root.addView(scroll, new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, 0, 1f));

        grid = new GridLayout(this);
        grid.setColumnCount(GRID_COLUMNS);
        grid.setUseDefaultMargins(true);
        scroll.addView(grid);

        buildGrid();
        setContentView(root);
    }

    private void buildGrid() {
        grid.removeAllViews();
        for (int i = 0; i < tableService.getTableCount(); i++) {
            TableCard tableCard = new TableCard(this, i, this, this, this);
            tableCard.setAmount(tableService.getTableAmount(i));
            tableCard.setPaid(tableService.isTablePaid(i));
            
            GridLayout.LayoutParams lp = new GridLayout.LayoutParams();
            lp.width = 0;
            lp.height = ViewGroup.LayoutParams.WRAP_CONTENT;
            lp.columnSpec = GridLayout.spec(GridLayout.UNDEFINED, 1f);
            lp.setMargins(12, 12, 12, 12);
            tableCard.getCard().setLayoutParams(lp);

            tableCards[i] = tableCard;
            grid.addView(tableCard.getCard());
        }
    }

    @Override
    public void onChargeClick(int tableIndex) {
        double amount = tableService.getTableAmount(tableIndex);
        new AlertDialog.Builder(this)
                .setTitle("Charge Table " + (tableIndex + 1))
                .setMessage("Do you want to charge " + currencyFormatter.format(amount) + "?")
                .setPositiveButton("Charge", (d, which) -> startPaymentForTable(tableIndex, amount))
                .setNegativeButton("Cancel", null)
                .show();
    }

    @Override
    public void onSplitClick(int tableIndex) {
        try {
            Intent intent = new Intent("app.honei.terminal.INIT_TAB_PAYMENT");
            intent.putExtra("tab", tableService.buildTabPayload(tableIndex));
            pendingTableIndex = tableIndex;
            startActivityForResult(intent, REQ_TAB_PAYMENT);
        } catch (JSONException | android.content.ActivityNotFoundException e) {
            showMessage("❌ Split", "Could not open honei Terminal: " + e.getMessage());
        }
    }

    @Override
    public void onPrintClick(int tableIndex) {
        String payload = TicketBuilder.buildTicketPayload(tableIndex, tableService.getTableItems(tableIndex));

        Intent intent = new Intent("app.honei.terminal.PRINT_TICKET");
        intent.putExtra("data", payload);
        startActivityForResult(intent, REQ_PRINT);
    }

    private void startPaymentForTable(int tableIndex, double amount) {
        pendingTableIndex = tableIndex;

        Intent intent = new Intent("app.honei.terminal.INIT_PAYMENT");
        intent.putExtra("amount", String.format(Locale.US, "%.2f", amount));

        startActivityForResult(intent, REQ_PAYMENT);
    }

    @Override
    @SuppressWarnings("deprecation")
    protected void onActivityResult(int requestCode, int resultCode, Intent data) {
        super.onActivityResult(requestCode, resultCode, data);

        if (requestCode == REQ_PAYMENT) {
            handlePaymentResult(resultCode, data);
        } else if (requestCode == REQ_TAB_PAYMENT) {
            handleTabPaymentResult(data);
        } else if (requestCode == REQ_PRINT) {
            handlePrintResult(resultCode, data);
        }
    }

    private void handlePaymentResult(int resultCode, Intent data) {
        if (data == null) {
            showResultDialog(false, 0.0, 0.0, "No data");
            return;
        }
        
        String status = data.getStringExtra("status");
        double amount = data.getDoubleExtra("amount", 0.0);
        double tip = data.getDoubleExtra("tip", 0.0);
        String paymentId = data.getStringExtra("paymentId");

        boolean ok = (resultCode == RESULT_OK) && "completed".equalsIgnoreCase(status);

        String log = "status=" + status + ", amount=" + amount + ", tip=" + tip + ", paymentId=" + paymentId;
        Log.d(TAG, "Payment result: " + log);

        if (ok && pendingTableIndex >= 0 && pendingTableIndex < tableService.getTableCount()) {
            tableService.setTablePaid(pendingTableIndex, true);
            tableCards[pendingTableIndex].setPaid(true);
        }

        showResultDialog(ok, amount, tip, null);
        pendingTableIndex = -1;
    }

    /**
     * INIT_TAB_PAYMENT result: `status` (completed, partial or cancelled),
     * `totalDue` and the new `splits` (JSON array), or `error` when rejected.
     */
    private void handleTabPaymentResult(Intent data) {
        int tableIndex = pendingTableIndex;
        pendingTableIndex = -1;
        if (data == null || data.getExtras() == null || tableIndex < 0) {
            showMessage("❌ Split", "No result from honei Terminal");
            return;
        }
        String error = data.getStringExtra("error");
        if (error != null) {
            showMessage("❌ Split rejected", error);
            return;
        }
        try {
            JSONArray splits = new JSONArray(String.valueOf(data.getStringExtra("splits")));
            Object due = data.getExtras().get("totalDue");
            double totalDue = due instanceof Number ? ((Number) due).doubleValue() : 0.0;
            Log.d(TAG, "Tab payment result: status=" + data.getStringExtra("status")
                    + ", totalDue=" + totalDue + ", splits=" + splits);

            tableService.applyTabResult(tableIndex, totalDue, splits);
            tableCards[tableIndex].setAmount(tableService.getTableAmount(tableIndex));
            tableCards[tableIndex].setPaid(tableService.isTablePaid(tableIndex));
            showMessage("Split: " + data.getStringExtra("status"),
                    "Due: " + currencyFormatter.format(totalDue) + "\n\n" + splits.toString(2));
        } catch (JSONException e) {
            showMessage("❌ Split", "Invalid result: " + e.getMessage());
        }
    }

    private void showMessage(String title, String message) {
        new AlertDialog.Builder(this)
                .setTitle(title)
                .setMessage(message)
                .setPositiveButton("OK", null)
                .show();
    }

    private void handlePrintResult(int resultCode, Intent data) {
        boolean ok = (resultCode == RESULT_OK);
        String status = data != null ? data.getStringExtra("errorMessage") : null;
        String msg = ok ? "Ticket sent to printer" : "Could not print ticket";
        if (status != null) msg += "\nStatus: " + status;

        new AlertDialog.Builder(this)
                .setTitle(ok ? "🖨️ Print" : "🖨️ Print Error")
                .setMessage(msg)
                .setPositiveButton("OK", null)
                .show();
    }

    private void showResultDialog(boolean ok, double amount, double tip, String fallbackMsg) {
        String title = ok ? "✅ Payment completed" : "❌ Payment failed";
        StringBuilder msg = new StringBuilder();

        if (fallbackMsg != null) {
            msg.append(fallbackMsg);
        } else {
            msg.append("Amount: ").append(currencyFormatter.format(amount));
            if (tip > 0.0) {
                msg.append("\nTip: ").append(currencyFormatter.format(tip));
            }
        }

        new AlertDialog.Builder(this)
                .setTitle(title)
                .setMessage(msg.toString())
                .setPositiveButton("OK", null)
                .show();
    }
}
