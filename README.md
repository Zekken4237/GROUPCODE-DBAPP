# Admin Portal Backend Integration

This project connects the admin dashboard HTML form to the Java backend and your MySQL database.

## Project layout

- `public/index.html` serves the admin dashboard.
- `src/web/AdminPortalServer.java` exposes the form endpoints.
- `src/database/*.java` contains the DAO and DB connection classes.
- `src/ui/Main.java` starts the web server.
- `sql/upgrade_workflows.sql` upgrades the schema with rejection-reason support and restaurant sales data for payout aggregation.

## Database setup

1. Run your base schema script so `food_delivery_admin` exists.
2. Run `sql/upgrade_workflows.sql` in MySQL Workbench.

That upgrade script adds:

- `restaurant_applications.rejection_reason`
- `restaurant_sales`
- sample April 2026 sales rows for restaurant `300001`

## Run it

1. Set your database credentials in the same terminal where you will start the app:

```powershell
$env:DB_USERNAME="root"
$env:DB_PASSWORD="your_mysql_password"
```

2. Compile:

```powershell
javac -d out src\database\*.java src\models\*.java src\web\*.java src\ui\*.java
```

3. Start the app with the bundled MySQL connector:

```powershell
java -cp "out;mysql-connector-j-9.6.0\mysql-connector-j-9.6.0\mysql-connector-j-9.6.0.jar" ui.Main
```

4. Open `http://localhost:8080`.

## What the app now enforces

- Restaurant approval requires an active `Restaurant Admin`, a pending application, and non-empty owner and permit details.
- Restaurant rejection requires an active `Restaurant Admin`, a pending application, and stores the rejection reason in MySQL.
- Rider approval requires an active `Rider Admin`, a pending application, and non-empty rider, vehicle, and license details.
- Monthly payout requires an active `Finance Admin` and aggregates gross sales from `restaurant_sales` for the selected month.

## Environment variables

- `DB_URL`
- `DB_USERNAME`
- `DB_PASSWORD`
- `PORT`
