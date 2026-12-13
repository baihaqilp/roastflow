import type { components } from './schema';

type Schemas = components['schemas'];

// Written by GlobalExceptionHandler, so it is not part of any controller signature in the generated spec.
export interface ApiErrorBody {
  timestamp: string;
  status: number;
  error: string;
  message: string;
  path: string;
}
export type TokenResponse = Schemas['TokenResponse'];
export type ProcessingBatch = Schemas['ProcessingBatchResponse'];
export type ProcessingStep = Schemas['ProcessingStepResponse'];
export type ProcessingMethodInfo = Schemas['ProcessingMethodResponse'];
export type ProcessingStepType = NonNullable<ProcessingStep['stepType']>;
export type ProcessingStatus = NonNullable<ProcessingBatch['status']>;

export interface Page<T> {
  content: T[];
  page: number;
  size: number;
  totalElements: number;
  totalPages: number;
}

export type CherryLot = Schemas['CherryLotResponse'];
export type ProcessingMethod = NonNullable<ProcessingBatch['processingMethod']>;
export type CreateProcessingBatchRequest = Schemas['CreateProcessingBatchRequest'];
export type RecordProcessingStepRequest = Schemas['RecordProcessingStepRequest'];
export type StartDryingRequest = Schemas['StartDryingRequest'];
export type CompleteProcessingBatchRequest = Schemas['CompleteProcessingBatchRequest'];
export type CancelProcessingBatchRequest = Schemas['CancelProcessingBatchRequest'];

export type GreenBeanLot = Schemas['GreenBeanLotResponse'];
export type RoastingBatch = Schemas['RoastingBatchResponse'];
export type RoastingTrace = Schemas['RoastingTraceabilityResponse'];
export type RoastLevel = NonNullable<RoastingBatch['roastLevel']>;
export type CreateRoastingBatchRequest = Schemas['CreateRoastingBatchRequest'];
export type Weighing = Schemas['WeighingResponse'];
export type RecordWeighingRequest = Schemas['RecordWeighingRequest'];
export type AdjustmentReason = RecordWeighingRequest['reason'];

export type Supplier = Schemas['SupplierResponse'];
export type Farm = Schemas['FarmResponse'];
export type CoffeeVariety = Schemas['CoffeeVarietyResponse'];
export type Purchase = Schemas['PurchaseResponse'];
export type PurchaseCommodity = NonNullable<Purchase['commodity']>;
export type CreateSupplierRequest = Schemas['CreateSupplierRequest'];
export type CreateFarmRequest = Schemas['CreateFarmRequest'];
export type CreateCoffeeVarietyRequest = Schemas['CreateCoffeeVarietyRequest'];
export type CreatePurchaseRequest = Schemas['CreatePurchaseRequest'];
export type CreateCherryLotRequest = Schemas['CreateCherryLotRequest'];
export type CreateGreenBeanLotRequest = Schemas['CreateGreenBeanLotRequest'];
export type GreenBeanSorting = Schemas['GreenBeanSortingResponse'];
export type GreenBeanDisposition = Schemas['GreenBeanDispositionResponse'];
export type SortGreenBeanLotRequest = Schemas['SortGreenBeanLotRequest'];
export type DisposeGreenBeanRequest = Schemas['DisposeGreenBeanRequest'];
export type DispositionType = DisposeGreenBeanRequest['dispositionType'];
export type GreenBeanGrade = NonNullable<GreenBeanLot['grade']>;
export type GreenBeanLotStatus = NonNullable<GreenBeanLot['status']>;

export type Reconciliation = Schemas['ReconciliationResponse'];
export type LotMismatch = Schemas['LotMismatch'];
export type User = Schemas['UserResponse'];
export type CreateUserRequest = Schemas['CreateUserRequest'];
export type SetPasswordRequest = Schemas['SetPasswordRequest'];
export type PurchaseForwardTrace = Schemas['PurchaseForwardTraceResponse'];
export type FarmForwardTrace = Schemas['FarmForwardTraceResponse'];
export type ForwardTraceSummary = Schemas['ForwardTraceSummary'];
export type GreenBeanLotNode = Schemas['GreenBeanLotNode'];

export type CodeFormat = Schemas['CodeFormatResponse'];
export type CodeType = NonNullable<CodeFormat['codeType']>;
export type CodeFormatPreview = Schemas['CodeFormatPreviewResponse'];

export type Product = Schemas['ProductResponse'];
export type Grind = NonNullable<Product['grind']>;
export type CreateProductRequest = Schemas['CreateProductRequest'];
export type BulkPrice = Schemas['BulkPriceResponse'];
export type BulkLotType = NonNullable<BulkPrice['lotType']>;
export type PackagingRun = Schemas['PackagingRunResponse'];
export type PackableProduct = Schemas['PackableProductResponse'];
export type CreatePackagingRunRequest = Schemas['CreatePackagingRunRequest'];
export type Sale = Schemas['SaleResponse'];
export type BusinessProfile = Schemas['BusinessProfileResponse'];
export type UpdateBusinessProfileRequest = Schemas['UpdateBusinessProfileRequest'];
export type SaleLine = Schemas['SaleLineResponse'];
export type SaleListItem = Schemas['SaleListItemResponse'];
export type SaleSummary = Schemas['SaleSummaryResponse'];
export type Sellable = Schemas['SellableResponse'];
export type SellableProduct = Schemas['SellableProduct'];
export type SellableLot = Schemas['SellableLot'];
export type CreateSaleRequest = Schemas['CreateSaleRequest'];
export type SaleLineType = NonNullable<SaleLine['lineType']>;
export type PaymentMethod = NonNullable<Sale['paymentMethod']>;
export type SaleStatus = NonNullable<Sale['status']>;
export type CreateOrderRequest = Schemas['CreateOrderRequest'];
export type PaySaleRequest = Schemas['PaySaleRequest'];
export type CostEntry = Schemas['CostEntryResponse'];
export type CostCategory = NonNullable<CostEntry['category']>;
export type CostTargetType = NonNullable<CostEntry['targetType']>;
export type CreateCostEntryRequest = Schemas['CreateCostEntryRequest'];
export type SaleCosting = Schemas['SaleCostingResponse'];
export type ProductProfitReport = Schemas['ProductProfitReport'];
export type ProductProfit = Schemas['ProductProfit'];
export type PurchaseProfit = Schemas['PurchaseProfit'];
export type PurchaseCosting = Schemas['PurchaseCostingResponse'];
export type StageCost = Schemas['StageCost'];
export type CostStage = NonNullable<StageCost['stage']>;
