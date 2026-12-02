# Android Architecture Components та MVVM

## LifecycleOwner

`LifecycleOwner` представляє об'єкт із життєвим циклом. Activity і Fragment можуть бути власниками життєвого циклу, а спостерігачі отримують події створення, запуску, паузи й знищення. Підписки, прив'язані до власника, можна автоматично обмежити активним станом інтерфейсу.

## LifecycleObserver

`LifecycleObserver` реагує на події власника, не вимагаючи розміщувати всю логіку життєвого циклу у Activity. Його застосовують, коли компонент має починати або зупиняти роботу відповідно до стану екрана.

## ViewModel

`ViewModel` зберігає стан і логіку представлення під час конфігураційних змін, наприклад повороту екрана. Він не повинен зберігати View, Activity чи контекст екрана. Дані, потрібні довше за один екран, зазвичай надходять із Repository.

## LiveData та MutableLiveData

`LiveData<T>` — спостережуване значення, яке доставляє оновлення активним власникам життєвого циклу. `MutableLiveData<T>` має методи зміни значення й зазвичай використовується всередині ViewModel; зовнішній інтерфейс публікують як `LiveData<T>`, щоб UI не змінював стан напряму.

## Взаємодія в MVVM

View відображає стан і передає дії користувача до ViewModel. ViewModel перевіряє/координує запит через Repository і публікує новий UI-стан через LiveData. Repository працює з джерелами даних і не залежить від конкретного Activity або View. LifecycleOwner спостерігає за LiveData; після переходу екрана у неактивний стан зайві оновлення UI не доставляються.

## Відмінність від retained fragments

Retained Fragment зберігає власний об'єкт під час пересоздання Activity і може тримати ExecutorService, Future та результат задачі. Новий Activity знаходить Fragment за тегом і перепідписується. Це підхід, передбачений методичкою лабораторної №3, але він зберігає керування задачами у фрагментах та вимагає вручну видаляти слухачів, щоб не утримувати стару Activity або її View.

ViewModel передає аналогічний UI-стан у компоненті, спеціально призначеному для цього, а LiveData обмежує доставку оновлень життєвим циклом підписника. Переписувати лабораторні проєкти на MVVM не вимагалося.

## Що застосовано у проєктах

- **RandomGallery:** фактично використовує retained `TaskManagerFragment` і `TaskResultsFragment`, `ExecutorService`, `Future`, `TaskSubject` та явне підписування/відписування у життєвому циклі Activity. Нові `ViewModel`, `LiveData` і `MutableLiveData` не застосовувалися.
- **SavingsCalculator:** фактично використовує `CalculationRepository`, `SavingsCalculationExecutor`, `Handler` та `CalculationObserver`; Executor належить процесному Repository, Activity спостерігає за станом лише між `onStart()` і `onStop()`. Нові `ViewModel`, `LiveData` і `MutableLiveData` не застосовувалися.
- `AppCompatActivity` реалізує `LifecycleOwner` через AndroidX, але у лабораторній логіці компоненти Android Architecture Components не використовують для зберігання задач або доставки результату.

Поточна реалізація RandomGallery обирає retained fragments, оскільки наявна AndroidX Fragment залежність підтримує `setRetainInstance(true)`, як прямо рекомендує методичка. Додавати залежність лише для ViewModel не потрібно.
