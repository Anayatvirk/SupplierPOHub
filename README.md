# JAVA-P021 – Supplier Purchase Order Hub (Eclipse project)

Programming in Java (25CSE0202). Menu-driven console application with MySQL (JDBC).
Concepts used: OOP, ArrayList, HashMap, Exception Handling, JDBC, Stream API.

## Files
| File | Purpose |
|---|---|
| `src/com/pohub/Main.java` | Start of the program and the console menu |
| `src/com/pohub/HubService.java` | Business rules and the three Stream API reports |
| `src/com/pohub/Database.java` | All JDBC code (MySQL) |
| `src/com/pohub/PurchaseOrder.java`, `OrderItem.java`, `Delivery.java`, `Supplier.java` | Data objects and order rules |
| `src/com/pohub/HubException.java` | All custom errors |
| `src/com/pohub/Tests.java` | Automatic test cases (uses a separate test database) |
| `database.sql` | Creates the MySQL tables (+ optional demo data) |

## Run in Eclipse
1. Run `database.sql` once in MySQL (Workbench, or `mysql -u root -p < database.sql`).
2. Eclipse: *File > Import > General > Existing Projects into Workspace* and select this folder.
3. Put `mysql-connector-j-8.0.33.jar` in the `lib` folder, then right-click the project > *Refresh*.
   (If it is not recognised: Project > Properties > Java Build Path > Libraries > Add JARs.)
4. Right-click `Main.java` > *Run As > Java Application*. Type your MySQL user (Enter = root) and password in the Console.
5. To run the tests: right-click `Tests.java` > *Run As > Java Application*.

The MySQL password is typed when the program starts, so it is never stored in the code or on GitHub.
