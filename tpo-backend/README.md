# TPO Aplicaciones Interactivas — E-commerce de juegos de mesa

API REST con Spring Boot + Spring Data JPA + MySQL + Spring Security (JWT).

**Modelo:** e-commerce con un vendedor único. La tienda es nuestra; los usuarios que
se registran son compradores.

**Estado:** backend completo, incluida la capa de seguridad, e integrado con el frontend React.

---

## 1. Qué está hecho

| Requisito | Estado |
|---|---|
| API REST sobre toda la información (completa o filtrada) | ✅ |
| Capa de persistencia sobre el negocio entregado | ✅ |
| Registro de usuarios (usuario, mail, contraseña, nombre y apellido) | ✅ |
| Autenticación mediante login | ✅ |
| Administración de cuentas con asignación de permisos | ✅ |
| Catálogo con foto y precio | ✅ |
| Búsqueda y filtrado por categoría, precio y texto | ✅ |
| Detalle del producto con imagen y descripción | ✅ |
| Agregar productos al carrito | ✅ |
| Producto sin stock: se indica y no se puede agregar al carrito | ✅ |
| Carrito: agregar, eliminar y modificar productos | ✅ |
| Checkout con cálculo automático del total | ✅ |
| Checkout descuenta stock y valida disponibilidad | ✅ |
| Pago simulado con tarjeta: crédito o débito, cuotas, aprobado o rechazado (extra) | ✅ |
| Alta de publicación con una o más fotos | ✅ |
| Publicación con descripción, categoría y precio | ✅ |
| Manejo de stock y descuentos individuales | ✅ |
| Baja de producto | ✅ |
| Reactivar un producto dado de baja, sin cargarlo de nuevo (pedido en la corrección) | ✅ |
| Interfaz de usuario dinámica (frontend) | ✅ |

### Una aclaración sobre el modelo

El proyecto adopta un modelo de e-commerce con un único vendedor. La aplicación administra un catálogo propio de 
juegos de mesa y los usuarios registrados reciben por defecto el rol de comprador.

`AuthenticationService` asigna automáticamente el rol `USER` a cada nuevo registro.

La relación entre `Category` y `Product` se modeló como `@OneToMany`, ya que una categoría puede agrupar varios productos.

---

## 2. Qué necesitás instalado

| Herramienta | Detalle |
|---|---|
| JDK 17 o superior | El proyecto compila con Java 17 (`release 17`) |
| MySQL Server 8 + Workbench | El servicio tiene que estar corriendo |
| Maven | No hace falta: el proyecto trae `mvnw` |
| Insomnia | Para probar los endpoints (ver sección 8) |

**Extensiones de VS Code:** **Extension Pack for Java** (Microsoft) y **Spring Boot
Extension Pack** (VMware).

---

## 3. Configuración (una sola vez por máquina)

### 3.1 Crear el esquema en MySQL

```sql
CREATE DATABASE ecommerce;
USE ecommerce;
```

No crees ninguna tabla a mano: las genera Hibernate a partir de las entidades.

### 3.2 Poner la contraseña

Copiá `application.properties.example` a `application.properties` dentro de
`src/main/resources/` y reemplazá `CAMBIAR_POR_TU_PASSWORD` por la contraseña de tu MySQL.
Ese archivo está incluido en el `.gitignore` para evitar subir credenciales y configuraciones locales al repositorio.

Ahí también están la clave y la expiración del token, que `JwtService` inyecta con
`@Value` para no dejar datos sensibles escritos en el código.

---

## 4. Levantar el proyecto

**VS Code:** abrí `tpo-backend`, abrí `DemoApplication.java` y tocá **Run**.

**Terminal:**

**Windows PowerShell:**

```powershell
.\mvnw.cmd spring-boot:run
```

**macOS/Linux:**

```bash
./mvnw spring-boot:run
```

La API queda en **http://localhost:4002**.

### Correr los tests

Contra H2 en memoria, sin necesidad de MySQL:

**Windows PowerShell:**

```powershell
.\mvnw.cmd test
```

**macOS/Linux:**

```bash
./mvnw test
```

Son **53 tests**: catálogo, filtros, publicación, stock, baja y reactivación, carrito, checkout, pago simulado, órdenes, toda la capa
de seguridad (registro, login, tokens manipulados, separación de roles) y la
administración de cuentas.

---

## 5. Con qué arranca la base

Al iniciar la aplicación contra un esquema vacío se cargan dos cosas.

### La cuenta de la tienda

`config/AdminBootstrap` crea la cuenta `ADMIN`. Es necesaria porque el registro público
asigna siempre el rol `USER`: sin ella nadie podría cargar el primer producto. El email y
la contraseña se leen de `application.properties` y no quedan escritos en el código.

```properties
app.admin.email=admin@juegosdemesa.com
app.admin.password=CAMBIAR_POR_UNA_PASSWORD_SEGURA
```

### El catálogo inicial

`config/DemoDataLoader` carga **8 juegos con sus fotos, las 4 categorías y dos compradores
de ejemplo**. Viene **encendido** (`app.seed-demo-data=true`).

Existe porque los productos viven en la base de datos, no en el repositorio: sin esto,
cada integrante que clona el proyecto levanta la tienda vacía y tiene que cargar todo a
mano antes de poder ver nada. Los tests automáticos usan el mismo catálogo como fixture.

Las fotos están en `src/main/resources/demo-images/` y se leen como recursos del
*classpath*, así que siguen funcionando cuando el proyecto se empaqueta en un `.jar`.

| Juego | Categoría | Precio | Stock | Descuento |
|---|---|---|---|---|
| Catan | Estrategia | 54.999 | 12 | 15% |
| Carcassonne | Estrategia | 42.500 | 7 | 10% |
| Ticket to Ride | Estrategia | 48.900 | 5 | — |
| Azul | Estrategia | 39.500 | **0** | — |
| Dixit | Cartas | 44.900 | 9 | 20% |
| Uno | Cartas | 9.900 | 40 | — |
| Codenames | Party games | 29.900 | 14 | — |
| Jenga | Familiar | 18.500 | 22 | 5% |

Azul va con stock 0 a propósito: sirve para mostrar que el catálogo lo marca como agotado
y que no se puede agregar al carrito.

Los dos compradores de ejemplo son `sofia@mail.com` y `martin@mail.com`, los dos con
contraseña `123456`.

> **Si ya tenías la base cargada, el catálogo inicial NO se carga.** El loader solo corre
> cuando la tabla de productos está vacía, para no pisar nunca datos que ya existen. Si
> tenés una base a medio llenar y querés empezar de cero:
>
> ```sql
> DROP DATABASE ecommerce; CREATE DATABASE ecommerce;
> ```
>
> y volvé a levantar el proyecto.

### Sobre las fotos

Las imágenes de los productos se reciben como archivos mediante `multipart/form-data`
y se almacenan en la base de datos como `BLOB`.

**Todo producto tiene que tener al menos una imagen.** Al crear un producto se pueden
enviar una o más imágenes utilizando el campo `images`. Al modificar un producto, si
se envían nuevas imágenes, reemplazan por completo las anteriores.

Las respuestas de la API devuelven las imágenes codificadas en Base64 para que puedan
ser utilizadas por el cliente.

## 6. Seguridad

Implementada mediante JWT, sin sesiones y con política
`STATELESS`. El token viaja en el header `Authorization: Bearer <token>` de cada request.

### Cómo obtener el token

```
POST /api/v1/auth/register     → alta de comprador, devuelve el token
POST /api/v1/auth/authenticate → login por email y contraseña, devuelve el token
```

Ambos devuelven:

```json
{ "access_token": "eyJhbGciOi...", "role": "USER", "username": "sofia" }
```

### Quién puede hacer qué

Está todo en **`controllers/config/SecurityConfig.java`**:

| Zona | Endpoints | Quién entra |
|---|---|---|
| Pública | `POST /api/v1/auth/**` | cualquiera |
| Pública | `GET /products`, `GET /products/{id}`, filtros | cualquiera, sin token |
| Pública | `GET /categories`, `GET /categories/{id}` | cualquiera, sin token |
| Tienda | `POST/PUT/PATCH/DELETE /products/**` | sólo **ADMIN** |
| Tienda | `GET /products/inactive` (productos dados de baja) | sólo **ADMIN** |
| Tienda | `POST /categories` | sólo **ADMIN** |
| Tienda | `/users/**` (administración de cuentas) | sólo **ADMIN** |
| Compradores | `/carts/**` | sólo **USER** |
| Compradores | `/orders/**` | sólo **USER** |
| Todo lo demás | — | autenticado (red de seguridad) |

El catálogo es público a propósito: se puede navegar sin registrarse.
La autenticación es necesaria al momento de utilizar el carrito.

### Piezas de la implementación

| Clase | Qué hace |
|---|---|
| `config/SecurityConfig` | Define el `SecurityFilterChain`: qué endpoint pide qué rol |
| `config/JwtAuthenticationFilter` | Corre una vez por request, **antes** del controller |
| `config/JwtService` | Arma, firma y valida los tokens |
| `config/ApplicationConfig` | Declara los beans: `UserDetailsService`, `AuthenticationManager`, `BCryptPasswordEncoder` |
| `auth/AuthenticationController` | Los dos endpoints públicos |
| `service/AuthenticationService` | Lógica de registro y login |

`User` implementa `UserDetails` y `Role` es un enum (`USER`, `ADMIN`), igual que en el
modelo de autenticación. Para Spring Security el "username" es el **email**: es con lo que se
loguea y lo que viaja en el `subject` del token.

### Decisiones propias de nuestro negocio

- **El registro fuerza rol `USER`.** El request ni siquiera acepta un campo `role`.
- **El carrito se crea junto con el usuario**, en la misma transacción del registro.
- **El `userId` salió de las URLs.** Antes era `/carts/3`; ahora es `/carts` y el usuario
  se toma del token. Si no, cualquier persona logueada podría leer el carrito de otra.
- **`GET /orders/{id}` valida que la orden sea tuya** y, si no lo es, responde **404** en
  lugar de 403: así no le confirma a nadie que esa orden existe.
- **El login fallido devuelve 401 con un mensaje genérico** (*"Email o contraseña
  incorrectos"*), sin aclarar cuál de los dos falló.
- **La tienda no tiene carrito.** El ADMIN vende, no compra: `/carts/**` es sólo de USER.

---

## 7. Endpoints

Base: `http://localhost:4002`

### Autenticación (público)

| Método | Ruta | Qué hace |
|---|---|---|
| POST | `/api/v1/auth/register` | Alta de comprador |
| POST | `/api/v1/auth/authenticate` | Login |

```json
{ "username": "juanp", "email": "juan@mail.com", "password": "123456",
  "name": "Juan", "surname": "Perez" }
```

### Catálogo (público)

| Método | Ruta | Qué hace |
|---|---|---|
| GET | `/products` | Catálogo con filtros y paginado |
| GET | `/products/{id}` | Detalle |
| GET | `/categories` | Lista de categorías |
| GET | `/categories/{id}` | Una categoría |

```
/products?page=0&size=10&categoryId=1&minPrice=10000&maxPrice=60000&onlyAvailable=true&search=catan
```

### Gestión de productos (ADMIN)

| Método | Ruta | Qué hace |
|---|---|---|
| POST | `/products` | Alta de publicación |
| PUT | `/products/{id}` | Modificar |
| PATCH | `/products/{id}/stock` | Manejo de stock |
| PATCH | `/products/{id}/discount` | Descuento individual |
| DELETE | `/products/{id}` | Baja (lógica) |
| GET | `/products/inactive` | Productos dados de baja |
| PATCH | `/products/{id}/activate` | Reactivar un producto dado de baja |
| POST | `/categories` | Crear categoría |

El alta y la modificación de productos utilizan `multipart/form-data`.

Ejemplo de campos para `POST /products`:

```text
name: Aventureros al Tren
description: Juego de rutas ferroviarias.
price: 70000
stock: 5
discount: 10
categoryId: 1
images: [archivo de imagen]
images: [otro archivo de imagen]
```

### Administración de cuentas (ADMIN)

| Método | Ruta | Qué hace |
|---|---|---|
| GET | `/users` | Listado de cuentas, paginado |
| GET | `/users/{id}` | Una cuenta |
| PATCH | `/users/{id}/role` | Asignación de permisos |

```json
{ "role": "ADMIN" }
```

Nunca devuelve contraseñas, ni siquiera hasheadas. Un administrador no puede cambiarse el
rol a sí mismo: si pudiera, la tienda podría quedarse sin ninguna cuenta capaz de
administrar productos.

> El **registro y el login no están acá**: se gestionan en
> `/api/v1/auth`. Este controller se encarga de la administración de cuentas
> de usuario y de la asignación de permisos.

### Carrito (USER)

| Método | Ruta | Qué hace |
|---|---|---|
| GET | `/carts` | Mi carrito |
| POST | `/carts/items` | Agregar producto |
| PUT | `/carts/items/{itemId}` | Cambiar cantidad |
| DELETE | `/carts/items/{itemId}` | Sacar una línea |
| DELETE | `/carts` | Vaciar |

### Órdenes (USER)

| Método | Ruta | Qué hace |
|---|---|---|
| POST | `/orders/checkout` | Checkout con pago simulado (el body trae la tarjeta) |
| GET | `/orders/my` | Mi historial |
| GET | `/orders/{id}` | Detalle de una orden mía |

### Pago simulado

El enunciado pide el checkout "sin procesamiento de pago", así que **no se cobra nada**.
Igual el checkout pide los datos de una tarjeta y una pasarela simulada
(`PaymentServiceImpl`) los valida como lo haría una real:

```json
{
  "paymentMethod": "CREDIT_CARD",
  "cardHolder": "Sofia Gomez",
  "cardNumber": "4111111111111111",
  "expiryMonth": 12,
  "expiryYear": 2030,
  "cvv": "123",
  "installments": 3
}
```

- `paymentMethod`: `CREDIT_CARD` (1, 3, 6 o 12 cuotas sin interés) o `DEBIT_CARD` (un pago).
- El número tiene que pasar el **algoritmo de Luhn** y la tarjeta no puede estar vencida: si no, **400**.
- Si la pasarela rechaza la tarjeta: **402 Payment Required**. No se crea la orden, no se
  descuenta stock y el carrito sigue igual (el checkout es `@Transactional`).
- La orden guarda solo la **marca y los últimos 4 números**. El número completo y el
  código de seguridad no se guardan en ningún lado.

| Tarjeta de prueba | Resultado |
|---|---|
| `4111 1111 1111 1111` (VISA) | Aprobada |
| `5555 5555 5555 4444` (Mastercard) | Aprobada |
| `3782 822463 10005` (American Express, código de 4 dígitos) | Aprobada |
| `4000 0000 0000 9995` | Rechazada: sin fondos (402) |
| `4000 0000 0000 0002` | Rechazada por el banco (402) |

---

## 8. Probar todo con Insomnia

En el proyecto está **`insomnia-tpo.json`**: una colección con **85 requests** que cubre
todos los endpoints, todos los caminos de error y todas las reglas de seguridad. De esas,
**38 son casos de error**.

La colección está preparada para **crear sus propios datos desde cero**. Para usarla con
los IDs esperados, desactivá antes la carga automática del catálogo demo poniendo
`app.seed-demo-data=false` en `application.properties` y arrancá con la base vacía.

**Importarla:** Insomnia → menú `File` (o botón `Create`) → **Import** → **From File**.

### Cómo arrancar

1. Carpeta **`00 - Autenticación`** → correr **`Login TIENDA`**.
2. Copiar el `access_token` de la respuesta (el string, sin las comillas).
3. Abrir el **Base Environment** y pegarlo en la variable `token_admin`.
4. Correr **`Registrar comprador`** y pegar su token en `token_user`.
5. Seguir con las carpetas 01 a 08 **en orden**.

> **Los requests que suben fotos necesitan que elijas el archivo a mano.** Insomnia no
> guarda la ruta del archivo dentro de la colección. En la pestaña *Multipart*, en el
> campo `images`, tocá **Choose File** y elegí
> `src/main/resources/demo-images/foto-producto.png`. Si lo dejás vacío, el backend
> responde 400, porque todo producto tiene que tener al menos una foto (eso es justo lo
> que prueba **`[400] Dejarlo sin fotos`**: ese es el único que va sin archivo).

| Carpeta | Qué muestra |
|---|---|
| 00 - Autenticación | Login, registro, y sus errores (401, 409, 400) |
| 01 - Categorías | La tienda crea las categorías; el comprador no puede |
| 02 - Cargar el catálogo | La tienda da de alta los 5 juegos + todas las validaciones |
| 03 - Catálogo público | Todo lo que se ve **sin token** |
| 04 - Sin token no se pasa | Los 401 de requests sin autenticación |
| 05 - Gestión de productos | Modificar, stock, descuentos, fotos, baja y reactivación |
| 06 - Carrito | Agregar, modificar, eliminar, y el 403 del admin |
| 07 - Checkout | El pago simulado (aprobado y rechazado), el descuento de stock y el historial |
| 08 - Administración de cuentas | Listado de cuentas y asignación de permisos |

Las requests marcadas con **[400]**, **[401]**, **[402]**, **[403]**, **[404]**, **[409]** o
**[204]** fallan **a propósito**: son las validaciones de negocio y las reglas de
seguridad.

### Antes de la demo

Los IDs de la colección asumen la base recién creada y sin el catálogo demo automático.
Antes de la clase, configurá `app.seed-demo-data=false`, apagá la app, corré el reset
y volvé a levantarla.

```bash
& "C:\Program Files\MySQL\MySQL Server 8.0\bin\mysql.exe" -u root -pTU_PASSWORD -e "DROP DATABASE ecommerce; CREATE DATABASE ecommerce;"
```

Al resetear, los tokens viejos dejan de servir. Hay que volver a hacer los dos primeros
pasos (Login TIENDA y Registrar comprador) y pegar los tokens nuevos.

## 9. Guion para la demo en clase

1. **Catálogo sin token** → `GET /products`. Se ve `finalPrice` con el descuento y
   `available: false` en Uno, que la colección carga con stock 0.
2. **Filtros** → `search=cartas&maxPrice=20000` y `onlyAvailable=true`.
3. **Chocar con la seguridad** → `GET /carts` sin token: **401**.
4. **Registro** → `POST /api/v1/auth/register`. Devuelve el token y `role: USER`.
5. **Login de la tienda** → token de ADMIN.
6. **Publicar** → `POST /products` con el token de ADMIN: **201**.
7. **Autorización** → la misma request con el token del comprador: **403**. Está
   autenticado, pero no autorizado.
8. **Stock y descuento** → `PATCH /products/6/stock` y `/discount`.
9. **Sin stock** → agregar Uno al carrito: **400**.
10. **Carrito** → agregar Catan x2 y luego otra unidad; queda en 3 unidades.
11. **Pago rechazado** → checkout con la tarjeta `4000 0000 0000 9995`: **402**. El
    carrito y el stock quedan como estaban.
12. **Checkout** → con `4111 1111 1111 1111`: **201** con el total, la marca y los últimos
    4 números. El stock de Catan baja de 12 a 9.
13. **Historial** → `GET /orders/my`.
14. **Token manipulado** → cambiarle una letra al token: **401**.

---

## 10. Estructura del proyecto

Arquitectura en 3 capas con inyección de dependencias: por cada entidad, controller,
interfaz de servicio, implementación y repositorio.

```
com.uade.tpo.demo
├── controllers/          Capa de tráfico HTTP (@RestController)
│   ├── auth/             Registro y login + sus DTO
│   ├── config/           Spring Security: SecurityConfig, JwtService,
│   │                     JwtAuthenticationFilter, ApplicationConfig
│   ├── CategoriesController        
│   ├── ProductsController
│   ├── CartsController
│   ├── OrdersController
│   └── GlobalExceptionHandler      Traduce excepciones a status code + JSON
├── service/              Lógica de negocio (interfaz + @Service)
├── repository/           Acceso a datos (@Repository extends JpaRepository)
├── entity/               Entidades JPA
│   └── dto/              Request y Response
├── exceptions/           Excepciones de negocio
├── config/
│   ├── AdminBootstrap     Crea la cuenta ADMIN de la tienda
│   ├── DemoDataLoader     Carga el catálogo inicial si la base está vacía
│   └── WebConfig          CORS para el frontend (puerto 5173)
```

### Relaciones entre entidades

| Relación | Dónde |
|---|---|
| OneToOne | `User` ↔ `Cart` |
| OneToMany / ManyToOne | `Category` → `Product`, `User` → `Order`, `Cart` → `CartItem`, `Order` → `OrderItem`, `Product` → `ProductImage` |

`Role` dejó de ser una entidad y pasó a ser un **enum**, igual que en el modelo de la
implementación: así `SecurityConfig` puede escribir `hasAuthority(Role.ADMIN.name())` y no hace
falta ni tabla ni repositorio de roles. Con eso desapareció el ManyToMany
`User` ↔ `Role` que había antes.

### Decisiones que conviene poder explicar

- **DTOs para las respuestas.** Las entidades no se serializan directo: las relaciones
  bidireccionales harían que Jackson entre en recursión infinita. Además el DTO expone
  `finalPrice` y `available`, que el frontend necesita.
- **`@EqualsAndHashCode(of = "id")` en las entidades.** El `@Data` de Lombok genera un
  `equals`/`toString` que recorre las dos puntas de cada relación y desborda la pila.
- **Baja lógica del producto.** Borrarlo de verdad rompería las órdenes que ya lo
  referencian: se marca `active = false` y desaparece del catálogo. Como sigue en la
  base, la tienda lo ve en `GET /products/inactive` y lo puede volver a publicar con
  `PATCH /products/{id}/activate`, con las mismas fotos, precio y stock, sin cargarlo
  de nuevo.
- **`@BatchSize` en las fotos y en la categoría.** Sin eso, listar 8 productos hacía 13
  consultas: una para los productos, una por cada categoría y una por las fotos de cada
  producto (el problema de las "N+1 consultas"). Ahora son 3, una por tabla.
- **`OrderItem` guarda precio y descuento del momento de la compra**, para que la orden no
  cambie si después se toca el precio.
- **`@Transactional` en checkout y en el registro.** Si falla el stock de una línea no se
  descuenta el de ninguna, y si falla el alta no queda un carrito huérfano. Es el principio
  de atomicidad de A.C.I.D.
- **Pago simulado detrás de una interfaz.** El checkout depende de `PaymentService`, no
  del simulador: para conectar una pasarela real se cambiaría solo la implementación. Se
  cobra después de validar el stock de todas las líneas, y si la tarjeta se rechaza el
  `@Transactional` deshace el descuento de stock. De la tarjeta se guardan solo la marca y
  los últimos 4 números.
- **El token lleva sólo el email.** Cuanto menos información viaje en el payload, mejor:
  con el email se recupera de la base todo lo demás, incluido el rol.
- **Lombok declarado como annotation processor en el `pom.xml`.** Desde Java 23 javac ya
  no ejecuta los processors que encuentra solos en el classpath.

---

## 11. Estado actual

- **Frontend React + Vite** implementado e integrado con el backend. Vive en su
  propio repositorio: https://github.com/tomasszk/mesa-llena-frontend
- Comunicación real mediante `fetch`, sin datos mockeados.
- Autenticación JWT integrada en el frontend.
- Catálogo, detalle de producto, filtros, carrito, checkout con pago simulado e historial de compras funcionando.
- Panel ADMIN para gestión de productos, categorías y usuarios.
- CORS habilitado para `localhost:5173`.
