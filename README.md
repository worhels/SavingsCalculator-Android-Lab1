# SavingsCalculator — Android, лабораторна робота №3

Навчальний застосунок з дисципліни «Програмування мобільних пристроїв», варіант №14. Java/XML app продовжує проєкт лабораторної №2: користувач вводить місячний дохід `M`, частку `p` (0 < p < 1), вибирає USD або EUR та отримує результат заощаджень.

## Архітектура

Навігація побудована на Activity з `ConstraintLayout`: `MainActivity → IncomeActivity → CurrencyActivity → ResultActivity`. Після натискання «Розрахувати» `CalculationRepository` публікує стан `LOADING` і передає роботу до `SavingsCalculationExecutor`. Він використовує один `ExecutorService`, читає `assets/exchange_rates.txt` та виконує формули `SavingsCalculator` у робочому потоці. `Handler(Looper.getMainLooper())` доставляє результат назад у Repository; номер покоління запиту не дає застарілому результату замінити актуальний. `ResultActivity` спостерігає за Repository у `onStart()` і відписується у `onStop()`; Repository не зберігає Activity.

Стан зберігається у процесному Repository під час повороту. Якщо процес Android знищено, новий екран може повторити розрахунок за параметрами з Intent. Executor зупиняється при остаточному завершенні головної Activity.

## Курси та розрахунки

`exchange_rates.txt` містить демонстраційні курси USD та EUR. Формули й валідація введених даних збережені з попередньої лабораторної. Результат показує валюту, вхідні параметри, курси та всі показники з двома десятковими знаками.

## Збірка й перевірка

Потрібні Android SDK 37, Java 11+ і емулятор або пристрій API 24+.

```powershell
.\gradlew.bat assembleDebug
.\gradlew.bat testDebugUnitTest
.\gradlew.bat connectedDebugAndroidTest
```

Матеріали лабораторної №3 та фактичні результати перевірок зберігаються в `evidence/lab3/`. Теоретичне пояснення Android Architecture Components і MVVM — у `docs/lab3_architecture.md`.
