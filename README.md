# Caisse: a cash register for a café

A REST API made with Spring Boot. The admin prepares the menu, the waiter takes the orders,
and the waiter or the cashier takes the payments. In the evening, the application says
if money is missing in the drawer.

## Technologies

Java 21, Maven, Spring Boot 3.5 (Web, Data JPA, Validation, Security), JWT (jjwt), MySQL, Lombok.
H2 (a database in memory) is used only for the tests.

## Run the project

1. Start MySQL (for example with XAMPP) on port 3306, user `root` without password.
   For another configuration, change `src/main/resources/application.properties`.
   The database `caisse` is created automatically.
2. Copy `secret.properties.example` to `secret.properties` (in the same folder as `pom.xml`)
   and write your own values: a JWT secret of 64 characters or more, and the admin password.
   Git ignores this file, so the secrets never go on GitHub.
3. Start the application:

```
mvn spring-boot:run
```

The API is on `http://localhost:8080`. At the first start, the application creates the 3 roles
and the first admin (`caisse.app.adminUsername`).

## Run the tests

```
mvn test
```

The tests start the real application and send real HTTP requests. They do not need MySQL.
There is one test file per step. `Step8FullDayTest` plays a full day in the café.

## Use Postman

1. Import `caisse.postman_collection.json`.
2. In the variables of the collection, put the admin password in `adminPassword`.
3. Run the folders in order. Each login saves the token, and each creation saves the id.

## Login

`POST /api/auth/signin` with `{"username":"...","password":"..."}` returns a `token`.
Send it with every other request: `Authorization: Bearer <token>`.

## Who can do what

| Action | Admin | Waiter | Cashier |
|---|---|---|---|
| Manage users | yes | no | no |
| Change the menu and the tables | yes | no | no |
| Change the orders | no | yes | no |
| Take payments, open and close their own cash session | no | yes | yes |
| Read everything except the users | yes | yes | yes |

## URLs

`/category`, `/product`, `/cafetable`, `/order`, `/orderitem` and `/user` all have:
`POST /save`, `GET /all`, `GET /getone/{id}`, `PUT /update/{id}`, `DELETE /delete/{id}`.

| Other URLs | Role |
|---|---|
| `POST /api/auth/signin` | Login |
| `POST /api/auth/signup` | Create a user (admin only) |
| `PUT /order/cancel/{id}` | Cancel an order |
| `GET /order/items/{id}` | The products of an order |
| `GET /order/total/{id}` | The total of an order |
| `POST /cashsession/open` | Open my cash session |
| `PUT /cashsession/close/{id}` | Close my cash session |
| `GET /cashsession/summary/{id}` | Expected money, counted money and difference |
| `GET /cashsession/all`, `GET /cashsession/getone/{id}` | Read the cash sessions |
| `POST /payment/cash`, `POST /payment/card` | Take a payment |
| `GET /payment/all`, `GET /payment/getone/{id}` | Read the payments |

Codes: 200 OK, 201 created, 204 deleted, 400 wrong data, 401 not logged in, 403 not allowed,
404 not found, 409 refused by a business rule.

## Entities

```
Category 1 --- N Product 1 --- N OrderItem N --- 1 Order N --- 1 CafeTable
                                                    1
                                                    |
                                                    N
RefreshToken 1 --- 1 User 1 --- N CashSession 1 --- N Payment (CashPayment or CardPayment)
                      N
                      |
                      N
                     Role
```

There is no loop. The order only keeps a copy of the waiter's username:
a relation between `Order` and `User` would create a loop.

## Business rules

- A table has only one open order.
- A paid or cancelled order can no longer be changed. After a first payment, products can only be added.
- A product that is not available cannot be ordered.
- The price always comes from the database and is copied in the order.
- An order can be paid in several payments, never more than the total. It becomes `PAID` when everything is paid.
- A user has only one open cash session, and needs it to take a payment.
- Change = amount given - amount.
- Expected money = opening amount + cash payments. Difference = counted amount - expected money.

## Code

| Package | Role |
|---|---|
| `models` | The entities |
| `repository` | Access to the database |
| `services` | The business rules |
| `controllers` | The URLs |
| `request`, `response` | The JSON of login and signup |
| `jwt` | Creates and reads the tokens |
| `config` | The security rules, the first roles and the first admin |
