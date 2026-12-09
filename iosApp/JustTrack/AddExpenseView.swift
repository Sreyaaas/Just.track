import SwiftUI

struct AddExpenseView: View {
    @ObservedObject var model: HomeModel
    @Environment(\.dismiss) private var dismiss
    @State private var amountText = ""
    @State private var note = ""
    @State private var categoryId: Int64?
    @State private var saving = false
    @FocusState private var amountFocused: Bool

    private var amountMinor: Int64? { Money.parse(amountText) }

    var body: some View {
        NavigationStack {
            Form {
                TextField("Amount", text: $amountText)
                    .keyboardType(.decimalPad)
                    .font(.title2.monospacedDigit())
                    .focused($amountFocused)
                TextField("Note", text: $note)
                Picker("Category", selection: $categoryId) {
                    Text("None").tag(Int64?.none)
                    ForEach(model.categories, id: \.id) { category in
                        Text(category.name).tag(Int64?.some(category.id))
                    }
                }
            }
            .navigationTitle("Expense")
            .navigationBarTitleDisplayMode(.inline)
            .toolbar {
                ToolbarItem(placement: .cancellationAction) {
                    Button("Cancel") { dismiss() }
                }
                ToolbarItem(placement: .confirmationAction) {
                    Button("Save") {
                        guard let minor = amountMinor else { return }
                        saving = true
                        Task {
                            if await model.addExpense(amountMinor: minor, categoryId: categoryId, note: note) {
                                dismiss()
                            }
                            saving = false
                        }
                    }
                    .disabled(amountMinor == nil || saving)
                }
            }
            .onAppear { amountFocused = true }
        }
    }
}
