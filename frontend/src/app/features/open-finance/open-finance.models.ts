export type BankItemExecutionStatus =
  | 'CREATED'
  | 'UPDATING'
  | 'UPDATED'
  | 'WAITING_USER_INPUT'
  | 'LOGIN_ERROR'
  | 'OUTDATED'
  | 'ERROR';

export type BankAccountType = 'BANK' | 'CREDIT';
export type BankAccountSubtype = 'CHECKING_ACCOUNT' | 'SAVINGS_ACCOUNT' | 'CREDIT_CARD';
export type CreditCardBillStatus = 'OPEN' | 'CLOSED' | 'PAID';
export type BankTransactionStatus = 'PENDING' | 'POSTED';
export type InboxStatus = 'PENDING_REVIEW' | 'IMPORTED' | 'RECONCILED' | 'IGNORED' | 'NOT_ELIGIBLE';
export type InboxSourceType = 'BANK_TRANSACTION' | 'CREDIT_CARD_BILL';
export type InboxHeuristicHint = 'NONE' | 'POSSIBLE_BILL_PAYMENT' | 'POSSIBLE_INTERNAL_TRANSFER';
export type TransactionType = 'INCOME' | 'EXPENSE';
export type TransactionStatus = 'ESTIMATED' | 'PENDING' | 'SETTLED';

export interface BankItemView {
  id: string;
  pluggyConnectionId: string;
  externalItemId: string;
  connectorId: number | null;
  connectorName: string;
  executionStatus: BankItemExecutionStatus;
  needsReauthentication: boolean;
  lastSyncedAt: string | null;
  lastErrorMessage: string | null;
}

export interface PluggyConnectionView {
  id: string;
  label: string;
  clientId: string;
  hasClientSecret: boolean;
  hasWebhookSecret: boolean;
  webhookUrl: string;
  defaultBeneficiaryId: string | null;
  active: boolean;
  createdAt: string;
  updatedAt: string;
  items: BankItemView[];
}

export interface ConnectionsListView {
  encryptionConfigured: boolean;
  connections: PluggyConnectionView[];
}

export interface CreateConnectionRequest {
  label: string;
  clientId: string;
  clientSecret: string;
  webhookSecret?: string | null;
  defaultBeneficiaryId?: string | null;
}

export interface UpdateConnectionRequest {
  label: string;
  clientId?: string | null;
  clientSecret?: string | null;
  webhookSecret?: string | null;
  clearWebhookSecret?: boolean;
  defaultBeneficiaryId?: string | null;
}

export interface ConnectTokenResult {
  accessToken: string;
  externalItemId: string | null;
}

export interface SyncSummary {
  bankItemId: string;
  connectorName: string;
  remoteRefreshTriggered: boolean;
  accountsSynced: number;
  transactionsAdded: number;
  transactionsUpdated: number;
  billsSynced: number;
  syncedAt: string;
}

export interface LinkItemResult {
  item: BankItemView;
  initialSync: SyncSummary;
}

export interface SyncAllResult {
  totalItems: number;
  succeededCount: number;
  failedCount: number;
  outcomes: {
    bankItemId: string;
    connectorName: string;
    success: boolean;
    summary: SyncSummary | null;
    errorMessage: string | null;
  }[];
}

export interface AccountSummaryView {
  id: string;
  bankItemId: string;
  institutionName: string;
  itemStatus: BankItemExecutionStatus;
  name: string;
  customName: string | null;
  displayName: string;
  accountType: BankAccountType;
  subtype: BankAccountSubtype;
  numberMask: string | null;
  currencyCode: string;
  balance: number;
  defaultBeneficiaryId: string | null;
  defaultBeneficiaryName: string | null;
  syncToInbox: boolean;
  lastSyncedAt: string | null;
}

export interface CreditCardSummaryView {
  id: string;
  bankItemId: string;
  institutionName: string;
  itemStatus: BankItemExecutionStatus;
  name: string;
  customName: string | null;
  displayName: string;
  numberMask: string | null;
  currencyCode: string;
  currentBillAmount: number;
  creditLimit: number | null;
  availableCreditLimit: number | null;
  balanceCloseDate: string | null;
  balanceDueDate: string | null;
  defaultBeneficiaryId: string | null;
  defaultBeneficiaryName: string | null;
  syncToInbox: boolean;
  lastSyncedAt: string | null;
}

export interface OpenFinanceOverviewView {
  hasConnections: boolean;
  totalBankBalance: number;
  pendingInboxCount: number;
  bankAccounts: AccountSummaryView[];
  creditCards: CreditCardSummaryView[];
}

export interface UpdateAccountConfigRequest {
  customName: string | null;
  defaultBeneficiaryId: string | null;
  syncToInbox: boolean;
}

export interface CreditCardBillSummaryView {
  id: string;
  externalBillId: string;
  status: CreditCardBillStatus;
  dueDate: string;
  closeDate: string | null;
  totalAmount: number;
  inboxStatus: InboxStatus;
  linkedTransactionId: string | null;
  linkedBudgetId: string | null;
  linkedCompetenceMonth: string | null;
}

export interface CreditCardPurchaseView {
  id: string;
  transactionDate: string;
  description: string;
  merchantName: string | null;
  amount: number;
  pluggyCategoryId: string | null;
  pluggyCategoryName: string | null;
  installmentNumber: number | null;
  totalInstallments: number | null;
  bankStatus: BankTransactionStatus;
}

export interface CreditCardDetailView {
  card: CreditCardSummaryView;
  bills: CreditCardBillSummaryView[];
  selectedBill: CreditCardBillSummaryView | null;
  filteredPurchasesTotal: number;
  purchases: CreditCardPurchaseView[];
}

export interface InboxItemView {
  sourceType: InboxSourceType;
  id: string;
  bankAccountId: string;
  accountDisplayName: string;
  institutionName: string;
  transactionType: TransactionType;
  description: string;
  suggestedDescription: string;
  amount: number;
  referenceDate: string;
  competenceMonth: string;
  inboxStatus: InboxStatus;
  suggestedStatus: TransactionStatus;
  bankStatus: BankTransactionStatus | null;
  billStatus: CreditCardBillStatus | null;
  heuristicHint: InboxHeuristicHint;
  pluggyCategoryId: string | null;
  pluggyCategoryName: string | null;
  suggestedCategoryId: string | null;
  suggestedCategoryName: string | null;
  suggestedBeneficiaryId: string | null;
  suggestedBeneficiaryName: string | null;
  linkedTransactionId: string | null;
  linkedBudgetId: string | null;
  targetBudgetExists: boolean;
  deletedAtProvider: boolean;
}

export interface InboxPageView {
  pendingCount: number;
  items: InboxItemView[];
}

export interface InboxFilter {
  status?: InboxStatus | null;
  accountId?: string | null;
  sourceType?: InboxSourceType | null;
  competenceMonth?: string | null;
  search?: string | null;
}

export interface ImportInboxRequest {
  competenceMonth: string;
  type: TransactionType;
  description: string;
  amount: number;
  status: TransactionStatus;
  dueDate: string | null;
  paymentDate: string | null;
  categoryId: string | null;
  beneficiaryId: string | null;
  originId: string | null;
  notes: string | null;
}

export interface ImportResult {
  sourceType: InboxSourceType;
  sourceId: string;
  transactionId: string;
  monthlyBudgetId: string;
  competenceMonth: string;
  budgetCreated: boolean;
}

export interface BudgetTransactionCandidate {
  transactionId: string;
  monthlyBudgetId: string;
  type: TransactionType;
  description: string;
  amount: number;
  status: TransactionStatus;
  dueDate: string | null;
  categoryId: string | null;
  beneficiaryId: string | null;
  fromRecurrence: boolean;
}

export interface RankedCandidate {
  candidate: BudgetTransactionCandidate;
  score: number;
}

export interface CandidatesResult {
  competenceMonth: string;
  candidates: RankedCandidate[];
}

export interface ReconcileResult {
  sourceType: InboxSourceType;
  sourceId: string;
  transactionId: string;
  monthlyBudgetId: string;
  updatedAmount: number;
  updatedStatus: TransactionStatus;
  paymentDate: string | null;
}

export interface BatchItemRef {
  sourceType: InboxSourceType;
  id: string;
}

export interface BatchResult {
  totalRequested: number;
  succeededCount: number;
  failedCount: number;
  errors: { sourceType: InboxSourceType; id: string; message: string }[];
}

export interface CategoryMappingView {
  pluggyCategoryId: string;
  description: string;
  descriptionTranslated: string;
  parentId: string | null;
  lumoCategoryId: string | null;
  lumoCategoryName: string | null;
  lumoCategoryType: TransactionType | null;
}
