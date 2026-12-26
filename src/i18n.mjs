const keys='login register logout trial email password authTitle registerTitle intro download downloading downloadTitle downloadHelp catalog categories saved settings assistant offline online expired expiry search any noMatches results more back open details source save remove recent noSaved notes noteCopy noteSaved sync syncHelp refresh model modelHelp modelDownload modelReady assistantIntro symptom analyze suggest noSuggestion inspect preferences lang updates checkUpdate updateAvailable updateHelp downloadUpdate later current updatePerm installReady subscription account manage retry loading close network invalid_credentials email_exists try_later login_required subscription_required catalog_preparing integrity catalog_changed storage format signed_out release_error update_failed noRecent pending syncDone size mb homeTitle disclaimer subscriptions renew modelOld savedReady notReady searchExample'.split(' ');
const fa=[
 'ورود','ساخت حساب','خروج','یک ماه رایگان برای حساب جدید','ایمیل','رمز عبور','ورود به حساب','ساخت حساب',
 'مرجع همراه عیب‌یابی اسکانیا برای تعمیرگاه و ناوگان','دانلود کاتالوگ','در حال دانلود','بانک خطاها را دانلود کنید',
 'داده‌ها در حافظهٔ گوشی نگه‌داری می‌شوند تا در تعمیرگاه بدون اینترنت قابل استفاده باشند.',
 'کاتالوگ','سیستم‌ها','ذخیره‌ها','تنظیمات','دستیار','آفلاین','آنلاین','اشتراک پایان یافته','اعتبار تا',
 'کد یا نشانه، مثل EMS 49516','همهٔ سیستم‌ها','نتیجه‌ای پیدا نشد.','نتیجه','بیشتر','بازگشت','باز کردن','توضیحات فنی','صفحهٔ منبع','ذخیره','حذف',
 'بازدیدهای اخیر','کدی ذخیره نشده است.','یادداشت تعمیرگاه','کپی کد','یادداشت ذخیره شد.',
 'به‌روزرسانی کاتالوگ','آخرین نسخه را از سرور دریافت کنید.','بررسی نسخه','مدل آفلاین','مدل سبک برای رتبه‌بندی نشانه‌ها و کدهای مرتبط','دانلود مدل','مدل آماده است.',
 'نشانهٔ مشاهده‌شده یا کد روی دستگاه را وارد کنید.','مثلاً افت فشار سوخت و قطع ارتباط CAN','پیدا کردن کدهای مرتبط','کدهای مرتبط','کد مرتبطی پیدا نشد. نشانه یا کد دقیق‌تری وارد کنید.','مشاهدهٔ کد',
 'تنظیمات برنامه','زبان نمایش','به‌روزرسانی برنامه','بررسی نسخهٔ اندروید','نسخهٔ جدید موجود است','بسته از GitHub دریافت می‌شود. نصب با تأیید شما در اندروید انجام می‌شود.',
 'دانلود و نصب','بعداً','آخرین نسخه نصب است.','مجوز نصب این برنامه را در تنظیمات اندروید فعال کنید، سپس دوباره روی نصب بزنید.','تأیید نصب را در اندروید انجام دهید.',
 'اشتراک','حساب کاربری','مدیریت در وب','تلاش دوباره','در حال بارگذاری…','بستن','ارتباط با سرور برقرار نشد.',
 'ایمیل یا رمز عبور معتبر نیست. رمز باید حداقل ۱۰ کاراکتر باشد.','این ایمیل قبلاً ثبت شده است.','لطفاً کمی بعد دوباره تلاش کنید.','دوباره وارد حساب شوید.',
 'برای دانلود یا مشاهده، اشتراک را تمدید کنید.','کاتالوگ در حال آماده‌سازی است.','بررسی صحت فایل ناموفق بود.','نسخه تغییر کرد. دانلود را دوباره شروع کنید.',
 'ذخیره روی دستگاه انجام نشد.','نسخهٔ فایل پشتیبانی نمی‌شود.','از حساب خارج شدید.','بررسی نسخهٔ GitHub ممکن نشد.','دریافت یا نصب بسته ناموفق بود.',
 'هنوز کدی باز نشده است.','در حال پردازش…','کاتالوگ دستگاه به‌روز است.','حجم دانلود','مگابایت','بانک کدهای خطا','مرجع مستقل عیب‌یابی','اشتراک‌ها','تمدید اشتراک',
 'برای کاتالوگ جدید، نسخهٔ جدید مدل را دانلود کنید.','کد ذخیره شد.','هنوز آماده نیست.','مثلاً EMS 49516 یا فشار سوخت'
];
const en=[
 'Log in','Create account','Sign out','One free month with a new account','Email','Password','Log in to your account','Create an account',
 'A mobile Scania diagnostics reference for workshops and fleets','Download catalog','Downloading','Download the fault catalog',
 'The catalog stays on this device for use without internet in the workshop.',
 'Catalog','Systems','Saved','Settings','Assistant','Offline','Online','Subscription expired','Access until',
 'Code or symptom, e.g. EMS 49516','All systems','No matching codes.','results','More','Back','Open','Technical details','Source page','Save','Remove',
 'Recently viewed','No saved codes yet.','Workshop note','Copy code','Note saved.',
 'Update catalog','Check for the latest catalog from the server.','Check version','Offline model','Lightweight model for ranking symptoms and relevant codes','Download model','Model ready.',
 'Enter a symptom or a code shown on the diagnostic tool.','Example: low fuel pressure and CAN communication loss','Find related codes','Related codes','No matching codes. Try a more specific symptom or code.','View code',
 'App settings','Display language','App update','Check Android release','An update is available','The APK comes from GitHub. Android asks for confirmation before installing.',
 'Download and install','Later','You are on the latest version.','Allow installs from this app in Android settings, then choose install again.','Confirm installation in Android.',
 'Subscription','Account','Manage on the web','Try again','Loading…','Close','Could not connect to the server.',
 'Check your email and password. Passwords must contain at least 10 characters.','This email is already registered.','Please wait and try again.','Please log in again.',
 'Renew your subscription to download or view the catalog.','The catalog is being prepared.','The downloaded file did not pass verification.','The catalog changed. Restart the download.',
 'Could not save data on this device.','Unsupported file version.','Signed out.','Could not check the GitHub release.','Could not download or install the update.',
 'You haven’t opened any codes yet.','Working…','Your catalog is up to date.','Download size','MB','Fault code catalog','Independent diagnostic reference','Subscriptions','Renew subscription',
 'Download the latest model for the updated catalog.','Code saved.','Not ready yet.','Try EMS 49516 or fuel pressure'
];
const ru=[
 'Войти','Создать аккаунт','Выйти','Месяц бесплатно для нового аккаунта','Электронная почта','Пароль','Вход в аккаунт','Создание аккаунта',
 'Мобильный справочник Scania для мастерских и автопарков','Загрузить каталог','Загрузка','Загрузите каталог ошибок',
 'Каталог сохраняется на устройстве для работы в мастерской без интернета.',
 'Каталог','Системы','Сохранённое','Настройки','Помощник','Без сети','В сети','Подписка истекла','Доступ до',
 'Код или симптом, например EMS 49516','Все системы','Подходящих кодов нет.','результатов','Ещё','Назад','Открыть','Описание','Страница источника','Сохранить','Удалить',
 'Недавние','Сохранённых кодов нет.','Заметка мастерской','Копировать код','Заметка сохранена.',
 'Обновление каталога','Проверьте последнюю версию каталога на сервере.','Проверить версию','Автономная модель','Лёгкая модель для поиска кодов по симптомам','Загрузить модель','Модель готова.',
 'Введите симптом или код с диагностического прибора.','Например: низкое давление топлива и потеря связи CAN','Найти связанные коды','Связанные коды','Ничего не найдено. Уточните симптом или код.','Открыть код',
 'Настройки приложения','Язык интерфейса','Обновление приложения','Проверить обновления Android','Доступно обновление','APK загружается с GitHub. Для установки нужно подтверждение в Android.',
 'Загрузить и установить','Позже','Установлена последняя версия.','Разрешите установку из этого приложения в настройках Android и повторите установку.','Подтвердите установку в Android.',
 'Подписка','Аккаунт','Управление на сайте','Повторить','Загрузка…','Закрыть','Нет связи с сервером.',
 'Проверьте почту и пароль. В пароле должно быть не менее 10 символов.','Этот адрес уже зарегистрирован.','Попробуйте позже.','Войдите снова.',
 'Продлите подписку для доступа к каталогу.','Каталог готовится.','Проверка скачанного файла не пройдена.','Версия каталога изменилась. Повторите загрузку.',
 'Не удалось сохранить данные на устройстве.','Версия файла не поддерживается.','Вы вышли из аккаунта.','Не удалось проверить релиз GitHub.','Не удалось загрузить или установить обновление.',
 'Вы ещё не открывали коды.','Выполняется…','У вас актуальный каталог.','Размер загрузки','МБ','Коды неисправностей','Независимый справочник по диагностике','Подписки','Продлить подписку',
 'Загрузите новую модель для обновлённого каталога.','Код сохранён.','Ещё не готово.','Например, EMS 49516 или давление топлива'
];
const values={fa,en,ru};
export const languages={fa:'فارسی',en:'English',ru:'Русский'};
export function copy(lang) {
 return Object.fromEntries(keys.map((key,i)=>[key,values[lang]?.[i]??en[i]]));
}
export const region=lang=>({fa:'fa-IR',en:'en-GB',ru:'ru-RU'}[lang]);
