# Honei Terminal Intent Test App

A test Android application for integrating with Honei Terminal payment system. This app simulates a Point of Sale (POS) system with multiple tables and demonstrates how to integrate payment and printing functionality.

## Features

- **Table Management**: 12 tables with randomly generated orders, kept on the device with their splits until "New tables"
- **Payment Integration**: Test payment processing with Honei Terminal
- **Ticket Printing**: Generate and print receipts for tables
- **Clean Architecture**: Separated concerns with models, services, and UI components

## Project Structure

```
app/src/main/java/app/honei/honei_terminal_intent_test_app/
├── MainActivity.java                 # Main activity with UI setup
├── models/                          # Data models
│   ├── ModifierDef.java            # Menu item modifiers
│   ├── MenuItemDef.java            # Menu item definitions
│   └── TicketItem.java             # Ticket line items
├── data/
│   └── MenuData.java               # Menu configuration
├── services/
│   └── TableService.java           # Table management and data generation
├── utils/
│   ├── MathUtils.java              # Math utility functions
│   └── TicketBuilder.java          # JSON ticket generation
└── ui/
    └── TableCard.java              # Table card UI component
```

## Getting Started

### Prerequisites

- Android Studio Arctic Fox or later
- Android SDK API level 21 or higher
- Honei Terminal app installed on the device

### Installation

1. Clone the repository:
   ```bash
   git clone https://github.com/Honeiapp/honei-terminal-intent-test-app.git
   cd honei-terminal-intent-test-app
   ```

2. Open the project in Android Studio

3. Sync Gradle files and build the project

4. Install the app on your device

### Usage

1. **Launch the app**: The main screen shows 12 tables with randomly generated orders

2. **Charge a table**: 
   - Tap "Charge" on any table
   - Confirm the payment amount
   - The Honei Terminal app will open for payment processing
   - After successful payment, the table will be marked as paid (green background)

3. **Split a table**:
   - Tap "Split" on any table
   - Honei Terminal opens the split view with the table's pending items
   - When the bill is paid in full, or the split view is closed with the X, the app gets the new splits and the amount due
   - The splits are kept (also when the app is closed) and sent back on the next Split, so what was paid shows as paid
   - "New tables" discards every table and its splits

4. **Print a ticket**:
   - Tap "Print Bill" on any table
   - A receipt will be generated and sent to the printer

## Integration Details

### Payment Intent

The app sends payment intents to Honei Terminal:

```java
Intent intent = new Intent("app.honei.terminal.INIT_PAYMENT");
intent.putExtra("amount", "12.50");
startActivityForResult(intent, REQ_PAYMENT);
```

### Payment Response

The payment result includes:
- `status`: "completed" for successful payments
- `amount`: The charged amount
- `tip`: Tip amount (if any)
- `paymentId`: Unique payment identifier

### Split Intent

The app sends the whole bill as JSON in the `tab` extra, with the splits honei Terminal handed back earlier. The terminal keeps no bill state: send it in full on every launch.

```java
Intent intent = new Intent("app.honei.terminal.INIT_TAB_PAYMENT");
intent.putExtra("tab", tabJson);
startActivityForResult(intent, REQ_TAB_PAYMENT);
```

```json
{
  "id": "table-4",
  "tableName": "Table 4",
  "numberOfGuests": 4,
  "totalDue": 13.06,
  "allowCashPayment": true,
  "items": [
    { "tabItemId": "item-1", "name": "Cheesecake", "quantity": 2, "price": 11.40,
      "modifierOptions": [{ "name": "Special sauce" }] },
    { "tabItemId": "item-2", "name": "Caesar Salad", "price": 10 }
  ],
  "splits": [
    { "id": "6b173f9f0dab0e11949af290", "type": "by_items", "amount": 3.34, "tip": 0,
      "paymentMethod": "card", "paidDate": 1765236000000,
      "card": { "brand": "VISA", "last4": "4242", "authorizationId": "123456" },
      "items": [{ "tabItemId": "item-2:1", "part": 1, "totalParts": 3, "amount": 3.34 }] },
    { "id": "6b1740220dab0e11949af2cd", "type": "by_amount", "amount": 5, "tip": 0,
      "paymentMethod": "cash", "paidDate": 1765236300000 }
  ]
}
```

- Only `id` and `totalDue` are required: `{ "id": "T-1", "totalDue": 21.40 }` charges by amount and by people.
- `items` are the bill lines. `price` is the line total with modifiers; a line with a whole `quantity` is split into units `item-1:1`, `item-1:2`… that can be paid one by one.
- What is pending on the items may exceed `totalDue`, never fall short of it.
- `numberOfGuests` sets the people to split by (default 2).
- `allowCashPayment` shows cash, if the terminal allows it too.
- `splits` are the earlier results, unchanged.

The result includes:
- `status`: "completed" (paid in full), "partial" or "cancelled" (no payments)
- `id` and the new `totalDue`
- `splits`: JSON array with the payments made in this launch, in the shape above. `items` lists each unit paid, or each part (`part`, 1-based, of `totalParts`); `shares` (`paid` of `total`) is set when paid by people. `id` is the honei payment; null for cash counted by hand.
- `error` instead, when the bill is rejected

### Print Intent

The app sends print intents with JSON ticket data:

```java
Intent intent = new Intent("app.honei.terminal.PRINT_TICKET");
intent.putExtra("data", jsonTicketPayload);
startActivityForResult(intent, REQ_PRINT);
```

## Configuration

### Menu Items

Edit `MenuData.java` to customize the menu items and modifiers:

```java
public static final MenuItemDef[] MENU = new MenuItemDef[] {
    new MenuItemDef("Cheeseburger", 12.50, EXTRA_CHEESE, BACON, SPECIAL_SAUCE),
    // Add more items...
};
```

### Table Count

Modify `TABLE_COUNT` in `TableService.java` to change the number of tables.

## Development

### Building

```bash
./gradlew assembleDebug
```

### Testing

```bash
./gradlew test
```

## License

This project is proprietary software owned by Honei.

## Support

For support and questions, please contact the Honei development team. 