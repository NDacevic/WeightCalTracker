# Saved Foods — Brief for the Visual Design

This document says what the saved foods feature does: what the user can do, what each screen holds, and the states it can be in. It does not say how anything should look. Layout, colours, type, sizes and spacing are yours to decide.

Design it in the app's current theme (Deep Ocean), so that it fits with the screens that already have it: Home, Calculators, History, Settings and the entry editor.

---

## 1. The app in short

A personal Android app for logging body weight and calories, used every day.

- **A calorie entry** has a number of kcal and, optionally, a meal name ("Lunch", "Pizza").
  - The kcal field takes a calculation, such as `700+300+550` or `239×1,5`. The entry keeps the calculation, so it can be read and changed later.
- **The calorie editor** is a sheet that rises from the bottom with:
  - the date,
  - the kcal field with its result line ("= 1550 kcal"),
  - the meal field,
  - a Save button, and Delete when editing a saved entry,
  - the app's own keypad.

    The keypad has five rows of four keys:
    - `(` `)` `⌫` `÷`
    - `7` `8` `9` `×`
    - `4` `5` `6` `−`
    - `1` `2` `3` `+`
    - `,` `0` (two keys wide) `=`

    Holding `⌫` clears the field; `=` turns a calculation into its result.
- **The bottom navigation** today has Home, Calculators and Graph. Settings opens from the top bar.

## 2. What saved foods are for

Today, logging a portion means looking up the food's calories elsewhere and typing something like `239×1,5`. Saved foods keep those values in the app. Picking a food and typing the amount writes that calculation into the kcal field.

## 3. A food

| Part | What it is |
|---|---|
| **Name** | Required, such as "Grilled chicken" or "Whiskey". No two foods may have the same name; capitals don't count, so "Rice" and "rice" are the same. |
| **Category** | Optional. Picked from the categories already in use, or a new one typed in (see 3.1). |
| **Unit** | One of three: **per 100 g** for most foods, **per cl** for drinks, **per item** for things counted whole. |
| **kcal per unit** | A whole number from 0 to 9999. "239" per 100 g, "25" per cl, "750" per item. |
| **Item name** | Only for per item, and optional: what one item is, such as "dough" or "slice". Without it, the app says "item". |

Examples:

| Name | Category | Unit | kcal |
|---|---|---|---|
| Grilled chicken, with skin | Meat | per 100 g | 239 |
| Cooked rice | Other | per 100 g | 121 |
| Kiwi | Fruit | per 100 g | 56 |
| Whiskey | Drinks | per cl | 25 |
| Stout beer | Drinks | per cl | 60 |
| Pizza dough | Other | per item (dough) | 750 |

Names can be long, and in Swedish, with letters like å, ä and ö. For example, "Hel kyckling, m. skinn, grillad" and "Källarfranska".

### 3.1 Categories

The user makes the categories; there is no fixed list and no screen for managing them.

- **A category exists while at least one food is in it.** There are none to start with. When the last food in a category is moved out or deleted, the category is gone.
- **Choosing one:** the food form offers the categories in use, in alphabetical order, plus a way to type a new one. A new category exists as soon as the food is saved.
- **Capitals don't count:** typing "meat" when "Meat" exists picks "Meat"; there are never two categories differing only in capitals.
- **Renaming:** there is no separate rename. Moving every food to a new category name has the same effect, as the old category disappears with its last food.
- **No category:** a food without one is listed under **No category**, after the user's categories.
- Category names can be long and in Swedish ("Kött", "Ost", "Alkohol").

---

## 4. The Foods tab

A new tab in the bottom navigation, **Foods**, between Calculators and Graph. Like the other tabs, its top bar has the Settings button.

**What it holds**
- **The foods, by category:** each category under its name, categories in alphabetical order with No category last, and the foods in each in alphabetical order.
- **Each food's row:** the name, the kcal and the unit, such as "239 kcal / 100 g", "25 kcal / cl" or "750 kcal / dough".
- **A search field:** it filters the list by name as the user types, ignoring capitals.
- **An Add food button.**

**Adding and editing**
- Add food, or tapping a food, opens the food form, in a sheet or a screen of its own. The form holds every part of section 3, with Save. When editing a saved food, it also has Delete.
- The name is typed with the phone's keyboard. kcal per unit is typed with the app's keypad, so a calculation like `1450÷6` works.
- The unit is a choice of three. The category is chosen from those in use, or a new one is typed with the phone's keyboard, as in 3.1.
- **Save is only possible** when the name is filled in and not already used, and kcal per unit is a valid number. The form says what is wrong: "Required", "Already a food called Kiwi", "Must be between 0 and 9999 kcal".
- **Deleting** shows a message with Undo, as deleting an entry does today.

**States to design**
- **No foods yet:** an empty state that says what saved foods are for and offers Add food.
- **A search with no match:** says so, and offers to add a food with the name searched for.
- **A long list:** 50 or more foods across 6 to 8 categories.

**Changes don't reach old entries.** An entry keeps its own calculation, so later changes to a food, or deleting it, don't affect entries already logged.

---

## 5. Picking a food in the calorie editor

**Opening the picker**
- The calorie editor gets a **Foods** button. It opens a food picker over the editor, in a sheet or a full screen.

**The picker**
- **What it holds:**
  - a search field,
  - the **recently used** foods first (up to 5),
  - then all foods by category, as on the Foods tab.
- **A shortcut:** the picker also has **New food**, which opens the food form. A food saved there is picked straight away.
- **Without foods,** the picker says so and offers New food.

**Typing the amount**
- Picking a food asks for the amount, typed with the app's keypad:
  - grams for per 100 g,
  - cl for per cl,
  - a number of items, which may be a fraction such as `0,5`, for per item.
- **The kcal for that amount shows as it is typed,** such as "150 g of Grilled chicken = 359 kcal".
- **Add** confirms. It's only possible when the amount is above 0.

**What Add does**
- The picker closes and the calculation is added to the kcal field:
  - per 100 g: kcal × grams ÷ 100, written as `239×1,5` for 150 g,
  - per cl: `25×4` for 4 cl,
  - per item: `750×0,5` for half a dough.
- If the kcal field already holds something, a `+` goes before it, so several foods make one entry: `239×1,5+121×2`.
- If the meal field is empty, it gets the food's name; if not, the meal is left as it is.
- The user can still change the calculation with the keypad before saving, and save as usual.

**Leaving without adding:** the user can go back from the amount step to the list, and close the picker without adding anything.

---

## 6. Rules for everything above

- **Numbers:** a decimal comma and no thousands separator: `2300 kcal`, `1,5`, `0,5 dough`.
- **kcal:** whole numbers. An entry's total is rounded when it is saved, as it is today.
- **Backups:** foods are included in a backup and restored with it. The restore summary also counts foods, as it counts entries and goals today. This only needs a line in the existing restore dialog.
- **Importing:** the app starts with no foods. Importing a list from a spreadsheet may come later and needs nothing in this design.

## 7. Screens and states to deliver

1. **The Foods tab:**
   - with foods in several categories, and some without one,
   - empty,
   - searching, with and without a match.
2. **The food form:**
   - adding,
   - editing with Delete,
   - with an error showing,
   - per item with an item name,
   - choosing a category: the ones in use, and typing a new one,
   - the first food, when there are no categories yet.
3. **The calorie editor with its new Foods button,** next to everything it already holds.
4. **The picker:**
   - with recently used foods and categories,
   - searching,
   - empty.
5. **The amount step:**
   - for per 100 g, per cl and per item,
   - with the kcal shown,
   - with the keypad.
6. **The calorie editor after two foods were added:** `239×1,5+121×2` in the kcal field and its result line, and the meal filled in.
